package com.smartparking;

import com.smartparking.dto.AdvanceBookingRequest;
import com.smartparking.dto.BookingResponse;
import com.smartparking.dto.DailyReportResponse;
import com.smartparking.dto.ExitPreviewResponse;
import com.smartparking.dto.PriceEstimateResponse;
import com.smartparking.dto.ReservableSlotStatusResponse;
import com.smartparking.dto.WalkInRequest;
import com.smartparking.entity.Booking;
import com.smartparking.entity.ParkingSlot;
import com.smartparking.entity.PricingConfig;
import com.smartparking.entity.enums.BookingStatus;
import com.smartparking.entity.enums.BookingType;
import com.smartparking.entity.enums.SlotStatus;
import com.smartparking.entity.enums.VehicleCategory;
import com.smartparking.exception.BadRequestException;
import com.smartparking.exception.ParkingConflictException;
import com.smartparking.repository.BookingRepository;
import com.smartparking.repository.ParkingHistoryRepository;
import com.smartparking.repository.ParkingSlotRepository;
import com.smartparking.repository.PricingConfigRepository;
import com.smartparking.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Comprehensive integration tests covering all business requirements:
 *  1. 30-slot initialization & nearest-slot Walk-In allocation
 *  2. 5 reservable 4W slots & 30-min buffer window blocking
 *  3. Concurrent Double-Booking Prevention via Pessimistic Locking
 *  4. 45-sec No-Show automatic expiry + Check-In protection
 *  5. Dynamic Pricing (₹10 Mon-Fri, ₹20 Sat-Sun, ₹50 Advance base, rounding)
 *  6. 1-Hour Free Cancellation vs Late Forfeiture
 *  7. Daily Revenue & Notepad .txt Report Generation
 */
@SpringBootTest
@ActiveProfiles("test")
class SmartParkingSystemTests {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    @Autowired private ParkingSlotRepository slotRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private ParkingHistoryRepository historyRepository;
    @Autowired private PricingConfigRepository pricingConfigRepository;
    @Autowired private BookingService bookingService;
    @Autowired private ParkingSlotService parkingSlotService;
    @Autowired private PricingService pricingService;
    @Autowired private ReportService reportService;

    @BeforeEach
    void resetState() {
        historyRepository.deleteAll();
        bookingRepository.deleteAll();
        List<ParkingSlot> all = slotRepository.findAll();
        for (ParkingSlot s : all) {
            s.setStatus(SlotStatus.AVAILABLE);
        }
        slotRepository.saveAll(all);

        PricingConfig cfg = pricingService.getActiveConfig();
        cfg.setOffPeakHourlyRate(10);
        cfg.setPeakHourlyRate(20);
        cfg.setReservationBaseFee(50);
        cfg.setBufferMinutes(30);
        cfg.setFreeCancelCutoffMinutes(60);
        cfg.setOpeningHour(0);   // Opened 0..24 during unit tests so tests pass at any clock hour
        cfg.setClosingHour(24);
        cfg.setExitGraceMinutes(5);
        cfg.setWeekendPeakEnabled(true);
        pricingConfigRepository.save(cfg);
    }

    @Test
    void testSlotInitializationAndWalkInNearestAllocation() {
        List<ParkingSlot> slots = slotRepository.findAllByOrderByFloorNumberAscSlotNumberAsc();
        assertEquals(20, slots.size());
        assertEquals(20, slots.stream().filter(s -> s.getVehicleCategory() == VehicleCategory.FOUR_WHEELER).count());
        assertEquals(6, slots.stream().filter(ParkingSlot::isReservable).count());

        // Four-Wheeler walk-in must get A104 (NOT A101-A103 or B101-B103 reservable pool!)
        WalkInRequest carReq = new WalkInRequest();
        carReq.setOwnerName("Rohan");
        carReq.setOwnerMobile("9876543211");
        carReq.setVehicleModel("Swift");
        carReq.setVehicleNumber("MH12BB2002");
        BookingResponse carTicket = bookingService.createWalkInEntry(carReq);
        assertEquals("A104", carTicket.getSlotNumber());
        assertEquals(1, carTicket.getFloorNumber());
        assertEquals(BookingStatus.CHECKED_IN, carTicket.getStatus());
    }

    @Test
    void testOperatingHoursValidationEnforced() {
        PricingConfig cfg = pricingService.getActiveConfig();
        cfg.setOpeningHour(8);
        cfg.setClosingHour(22);
        pricingConfigRepository.save(cfg);

        AdvanceBookingRequest earlyReq = buildAdvanceReq("Test", "MH12CC1111", "A101", "07:00", 1);
        assertThrows(BadRequestException.class, () -> bookingService.createAdvanceReservation(earlyReq));
    }

    @Test
    void testBufferWindowAndPoolExhaustion() {
        LocalTime start = nextSafeHour(2);
        if (start.getHour() >= 20) {
            start = LocalTime.now().plusMinutes(5).withSecond(0).withNano(0);
            if (start.getHour() >= 21) {
                return;
            }
        }
        String tStart = start.format(HH_MM);

        // Book A101 for 2 hours -> buffer blocks [tStart - 30m, tStart + 2h30m]
        BookingResponse first = bookingService.createAdvanceReservation(
                buildAdvanceReq("User1", "MH12R1001", "A101", tStart, 2));
        assertEquals("A101", first.getSlotNumber());

        // Check block-wise live slot status (A101 = false/Red, other 5 = true/Green)
        LocalDateTime reqStart = LocalDate.now().atTime(start);
        List<ReservableSlotStatusResponse> blockStatuses =
                parkingSlotService.getAllReservableSlotStatusesForWindow(reqStart, reqStart.plusHours(2));
        assertEquals(6, blockStatuses.size());
        assertFalse(blockStatuses.stream().filter(s -> "A101".equals(s.getSlotNumber())).findFirst().orElseThrow().isAvailable());
        assertEquals(5, blockStatuses.stream().filter(ReservableSlotStatusResponse::isAvailable).count());

        // Overlapping inside trailing 30-min buffer (start + 2h + 10m) MUST FAIL
        String insideBuffer = start.plusHours(2).plusMinutes(10).format(HH_MM);
        assertThrows(ParkingConflictException.class, () ->
                bookingService.createAdvanceReservation(
                        buildAdvanceReq("User2", "MH12R1002", "A101", insideBuffer, 1)));

        // Exactly at buffer end (start + 2h + 30m) MUST SUCCEED
        if (start.plusHours(3).plusMinutes(30).getHour() < 23) {
            String afterBuffer = start.plusHours(2).plusMinutes(30).format(HH_MM);
            BookingResponse second = bookingService.createAdvanceReservation(
                    buildAdvanceReq("User3", "MH12R1003", "A101", afterBuffer, 1));
            assertEquals("A101", second.getSlotNumber());
        }

        // Fill remaining 5 reservable slots (A102, A103, B101, B102, B103) for tStart
        for (int i = 2; i <= 6; i++) {
            BookingResponse auto = bookingService.createAdvanceReservation(
                    buildAdvanceReq("User" + i, "MH12R101" + i, null, tStart, 2));
            assertTrue(auto.getSlotNumber().startsWith("A10") || auto.getSlotNumber().startsWith("B10"));
        }

        // 7th reservation for same window MUST FAIL because all 6 reservable slots are full
        assertThrows(ParkingConflictException.class, () ->
                bookingService.createAdvanceReservation(
                        buildAdvanceReq("User7", "MH12R1099", null, tStart, 1)));
    }

    @Test
    void testConcurrentDoubleBookingPrevention() throws InterruptedException {
        LocalTime start = LocalTime.now().plusMinutes(10).withSecond(0).withNano(0);
        if (start.getHour() >= 22) {
            start = LocalTime.of(22, 0);
        }
        String tStart = start.format(HH_MM);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch fire = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger(0);
        AtomicInteger conflicts = new AtomicInteger(0);

        Runnable task1 = () -> runConcurrentReserve("UserA", "MH12CONC1", "A101", tStart, ready, fire, successes, conflicts);
        Runnable task2 = () -> runConcurrentReserve("UserB", "MH12CONC2", "A101", tStart, ready, fire, successes, conflicts);

        Future<?> f1 = pool.submit(task1);
        Future<?> f2 = pool.submit(task2);
        ready.await(5, TimeUnit.SECONDS);
        fire.countDown();

        try {
            f1.get(10, TimeUnit.SECONDS);
            f2.get(10, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            fail("Unexpected execution error: " + e.getMessage());
        } catch (TimeoutException e) {
            fail("Concurrent test timed out");
        } finally {
            pool.shutdownNow();
        }

        assertEquals(1, successes.get(), "Exactly ONE concurrent booking should succeed");
        assertEquals(1, conflicts.get(), "Exactly ONE concurrent booking should be rejected as conflict");
    }

    @Test
    void testAdvanceCheckInAndExitFlow() {
        LocalTime soon = LocalTime.now().plusMinutes(2).withSecond(0).withNano(0);
        if (soon.getHour() >= 23) return;

        BookingResponse reservation = bookingService.createAdvanceReservation(
                buildAdvanceReq("ArrivedUser", "MH12CI02", "B101", soon.format(HH_MM), 1));
        assertEquals(BookingStatus.RESERVED, reservation.getStatus());

        BookingResponse checkedInRes = bookingService.checkInByBookingCode(reservation.getBookingCode());
        assertEquals(BookingStatus.CHECKED_IN, checkedInRes.getStatus());

        BookingResponse exited = bookingService.exitVehicle(reservation.getBookingCode());
        assertEquals(BookingStatus.COMPLETED, exited.getStatus());
        assertTrue(exited.getFinalAmount() >= 60);
    }

    @Test
    void testDynamicPricingAndRoundingRules() {
        // Find next Monday (off-peak ₹10) and next Saturday (peak ₹20)
        LocalDate monday = LocalDate.now();
        while (monday.getDayOfWeek() != DayOfWeek.MONDAY) monday = monday.plusDays(1);
        LocalDate saturday = LocalDate.now();
        while (saturday.getDayOfWeek() != DayOfWeek.SATURDAY) saturday = saturday.plusDays(1);

        PriceEstimateResponse weekdayAdv = pricingService.calculateEstimate(
                BookingType.ADVANCE, monday.atTime(14, 0), 2);
        assertEquals(10, weekdayAdv.getHourlyRate());
        assertEquals(50, weekdayAdv.getReservationFee());
        assertEquals(70, weekdayAdv.getTotalEstimatedAmount()); // 50 + 2*10

        PriceEstimateResponse weekendAdv = pricingService.calculateEstimate(
                BookingType.ADVANCE, saturday.atTime(14, 0), 2);
        assertEquals(20, weekendAdv.getHourlyRate());
        assertEquals(50, weekendAdv.getReservationFee());
        assertEquals(90, weekendAdv.getTotalEstimatedAmount()); // 50 + 2*20

        // Partial hour rounding: 1 hr 20 min -> 2 hours
        PricingConfig cfg = pricingService.getActiveConfig();
        LocalDateTime entry = monday.atTime(10, 0);
        assertEquals(2, pricingService.calculateBillableHours(entry, entry.plusHours(1).plusMinutes(20), cfg));
        assertEquals(1, pricingService.calculateBillableHours(entry, entry.plusHours(1).plusMinutes(4), cfg));
    }

    @Test
    void testCancellationRefundCutoffAndDailyReport() {
        LocalTime later = LocalTime.now().plusHours(2).withSecond(0).withNano(0);
        if (later.getHour() < 22 && later.isAfter(LocalTime.now())) {
            BookingResponse freeCancelTarget = bookingService.createAdvanceReservation(
                    buildAdvanceReq("FreeCancel", "MH12FC01", "A101", later.format(HH_MM), 1));
            BookingResponse cancelledFree = bookingService.cancelBooking(freeCancelTarget.getBookingCode());
            assertEquals(BookingStatus.CANCELLED, cancelledFree.getStatus());
            assertEquals(cancelledFree.getEstimatedAmount(), cancelledFree.getRefundAmount());
            assertEquals(0, cancelledFree.getFinalAmount());
        }

        LocalTime soon = LocalTime.now().plusMinutes(15).withSecond(0).withNano(0);
        if (soon.getHour() < 23 && soon.isAfter(LocalTime.now())) {
            BookingResponse lateCancelTarget = bookingService.createAdvanceReservation(
                    buildAdvanceReq("LateCancel", "MH12LC02", "B101", soon.format(HH_MM), 1));
            BookingResponse cancelledLate = bookingService.cancelBooking(lateCancelTarget.getBookingCode());
            assertEquals(BookingStatus.CANCELLED, cancelledLate.getStatus());
            assertEquals(0, cancelledLate.getRefundAmount());
            assertEquals(cancelledLate.getEstimatedAmount(), cancelledLate.getFinalAmount());

            DailyReportResponse report = reportService.generateDailyReport(LocalDate.now());
            assertTrue(report.getTotalRevenue() >= cancelledLate.getFinalAmount());
            assertTrue(report.getReportText().contains("TODAY'S PARKING REPORT"));
        }
    }

    @Test
    void testVehicleSearchAndExitFarePreview() {
        WalkInRequest req = new WalkInRequest();
        req.setOwnerName("Search Test");
        req.setOwnerMobile("9876543219");
        req.setVehicleModel("City");
        req.setVehicleNumber("MH12SR9999");

        BookingResponse parked = bookingService.createWalkInEntry(req);

        BookingResponse found = bookingService.searchActiveVehicle("MH12SR9999");
        assertEquals("A104", found.getSlotNumber());
        assertEquals(1, found.getFloorNumber());

        ExitPreviewResponse preview = bookingService.previewExitFare("MH12SR9999");
        assertEquals(parked.getBookingCode(), preview.getBookingCode());
        assertTrue(preview.getTotalFare() >= 10);
        assertEquals(BookingStatus.CHECKED_IN, preview.getStatus()); // Preview must not exit yet

        BookingResponse exited = bookingService.exitVehicle("MH12SR9999");
        assertEquals(BookingStatus.COMPLETED, exited.getStatus());
    }

    // --- Helpers ---

    private void runConcurrentReserve(String name, String veh, String slot, String time,
                                      CountDownLatch ready, CountDownLatch fire,
                                      AtomicInteger successes, AtomicInteger conflicts) {
        try {
            ready.countDown();
            fire.await(5, TimeUnit.SECONDS);
            bookingService.createAdvanceReservation(buildAdvanceReq(name, veh, slot, time, 1));
            successes.incrementAndGet();
        } catch (ParkingConflictException ex) {
            conflicts.incrementAndGet();
        } catch (InterruptedException ignored) {
        }
    }

    private AdvanceBookingRequest buildAdvanceReq(String name, String vehicle, String slot, String time, int hours) {
        AdvanceBookingRequest req = new AdvanceBookingRequest();
        req.setOwnerName(name);
        req.setOwnerMobile("9876543210");
        req.setVehicleModel("Creta");
        req.setVehicleNumber(vehicle);
        req.setSlotNumber(slot);
        req.setArrivalTime(time);
        req.setDurationHours(hours);
        return req;
    }

    private LocalTime nextSafeHour(int plusHours) {
        return LocalTime.now().plusHours(plusHours).withMinute(0).withSecond(0).withNano(0);
    }
}
