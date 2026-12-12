package com.smartparking.service;

import com.smartparking.dto.AdvanceBookingRequest;
import com.smartparking.dto.BookingResponse;
import com.smartparking.dto.DashboardSummaryResponse;
import com.smartparking.dto.ExitPreviewResponse;
import com.smartparking.dto.WalkInRequest;
import com.smartparking.entity.Booking;
import com.smartparking.entity.ParkingHistory;
import com.smartparking.entity.ParkingSlot;
import com.smartparking.entity.PricingConfig;
import com.smartparking.entity.enums.BookingStatus;
import com.smartparking.entity.enums.BookingType;
import com.smartparking.entity.enums.SlotStatus;
import com.smartparking.entity.enums.VehicleCategory;
import com.smartparking.exception.BadRequestException;
import com.smartparking.exception.ParkingConflictException;
import com.smartparking.exception.ResourceNotFoundException;
import com.smartparking.repository.BookingRepository;
import com.smartparking.repository.ParkingHistoryRepository;
import com.smartparking.repository.ParkingSlotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Core Business Logic Service for:
 *   1. Walk-In Vehicle Entry (auto-allocates nearest available slot by vehicle category)
 *   2. Same-Day Advance Reservation (5 dedicated 4-wheeler slots + 30-min buffer + Pessimistic Lock)
 *   3. Gate Check-In via Booking ID (protected against No-Show once checked in)
 *   4. Vehicle Exit & Dynamic Billing + History logging
 *   5. Cancellation with 1-Hour Free Refund Policy
 *   6. Live Admin Dashboard Statistics (all queried from MySQL)
 */
@Service
public class BookingService {

    private static final List<BookingStatus> ACTIVE_STATUSES =
            List.of(BookingStatus.RESERVED, BookingStatus.CHECKED_IN);
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final AtomicInteger CODE_SEQUENCE = new AtomicInteger(100);

    private final BookingRepository bookingRepository;
    private final ParkingSlotRepository slotRepository;
    private final ParkingHistoryRepository historyRepository;
    private final PricingService pricingService;
    private final ParkingSlotService slotService;

    public BookingService(BookingRepository bookingRepository,
                          ParkingSlotRepository slotRepository,
                          ParkingHistoryRepository historyRepository,
                          PricingService pricingService,
                          ParkingSlotService slotService) {
        this.bookingRepository = bookingRepository;
        this.slotRepository = slotRepository;
        this.historyRepository = historyRepository;
        this.pricingService = pricingService;
        this.slotService = slotService;
    }

    /**
     * Walk-In Parking Entry:
     *   - Verifies mall is within operating hours (08:00 - 22:00).
     *   - Uses PESSIMISTIC_WRITE lock on walk-in slots so simultaneous gate requests never clash.
     *   - Automatically assigns the nearest available slot (lowest floor & slot number).
     */
    @Transactional
    public BookingResponse createWalkInEntry(WalkInRequest req) {
        PricingConfig config = pricingService.getActiveConfig();
        LocalDateTime now = LocalDateTime.now();

        validateWithinOperatingHours(now, config);

        String normalizedVehicle = normalizeVehicleNumber(req.getVehicleNumber());
        ensureVehicleNotCurrentlyParked(normalizedVehicle);

        // Four-wheeler only system
        VehicleCategory category = VehicleCategory.FOUR_WHEELER;

        // Lock available walk-in slots (reservable = false)
        List<ParkingSlot> freeWalkInSlots = slotRepository.findAvailableWalkInSlotsForUpdate(
                category, SlotStatus.AVAILABLE);

        if (freeWalkInSlots.isEmpty()) {
            throw new ParkingConflictException(
                    "No walk-in parking slots available right now.");
        }

        // Nearest available slot is always index 0 because query sorts ASC
        ParkingSlot assignedSlot = freeWalkInSlots.get(0);
        assignedSlot.setStatus(SlotStatus.OCCUPIED);
        slotRepository.save(assignedSlot);

        int hourlyRate = pricingService.getApplicableHourlyRate(now, config);

        Booking booking = new Booking();
        booking.setBookingCode(generateBookingCode("WLK"));
        booking.setSlot(assignedSlot);
        booking.setOwnerName(req.getOwnerName().trim());
        booking.setOwnerMobile(req.getOwnerMobile().trim());
        booking.setVehicleCategory(category);
        booking.setVehicleModel(req.getVehicleModel().trim());
        booking.setVehicleNumber(normalizedVehicle);
        booking.setBookingType(BookingType.WALK_IN);
        booking.setStatus(BookingStatus.CHECKED_IN);
        booking.setScheduledStart(now);
        booking.setEffectiveStart(now);
        booking.setActualEntryTime(now);
        booking.setHourlyRate(hourlyRate);
        booking.setReservationFee(0);
        booking.setEstimatedAmount(hourlyRate); // Minimum 1st hour rate

        Booking saved = bookingRepository.save(booking);
        return toBookingResponse(saved, config,
                "Walk-in parked successfully at Slot " + assignedSlot.getSlotNumber() + " (Floor " + assignedSlot.getFloorNumber() + ").");
    }

    /**
     * Same-Day Advance Reservation (Four-Wheeler Only):
     *   - Validates operating hours (08:00 - 22:00) on today's date.
     *   - Acquires MySQL PESSIMISTIC_WRITE lock on target slot(s) to prevent double booking.
     *   - Enforces 30-minute buffer before & after each reservation:
     *       effectiveStart = scheduledStart - bufferMinutes
     *       effectiveEnd   = scheduledEnd   + bufferMinutes
     *   - Applies ₹50 reservation fee + (durationHours * ₹10 weekday OR ₹20 weekend).
     */
    @Transactional
    public BookingResponse createAdvanceReservation(AdvanceBookingRequest req) {
        PricingConfig config = pricingService.getActiveConfig();
        LocalDateTime now = LocalDateTime.now();

        LocalTime parsedTime = LocalTime.parse(req.getArrivalTime().trim());
        LocalDateTime scheduledStart = LocalDate.now().atTime(parsedTime);
        LocalDateTime scheduledEnd = scheduledStart.plusHours(req.getDurationHours());

        if (scheduledStart.isBefore(now.minusMinutes(1))) {
            throw new BadRequestException("Arrival time cannot be in the past. Please choose a current or upcoming time today.");
        }

        validateReservationWindow(scheduledStart, scheduledEnd, config);

        String normalizedVehicle = normalizeVehicleNumber(req.getVehicleNumber());
        // Prevent the same car from having two overlapping bookings at the same time
        List<Booking> vehicleOverlaps = bookingRepository.findOverlappingBookingsForVehicle(
                normalizedVehicle, ACTIVE_STATUSES, scheduledStart, scheduledEnd);
        if (!vehicleOverlaps.isEmpty()) {
            throw new ParkingConflictException(
                    "Vehicle " + normalizedVehicle + " already has an active booking (" +
                            vehicleOverlaps.get(0).getBookingCode() + ") during this time window.");
        }

        ParkingSlot chosenSlot = selectAndLockReservableSlot(req.getSlotNumber(), scheduledStart, scheduledEnd, config);

        int hourlyRate = pricingService.getApplicableHourlyRate(scheduledStart, config);
        int reservationFee = config.getReservationBaseFee();
        int estimatedAmount = reservationFee + (req.getDurationHours() * hourlyRate);
        int buffer = config.getBufferMinutes();

        Booking booking = new Booking();
        booking.setBookingCode(generateBookingCode("RES"));
        booking.setSlot(chosenSlot);
        booking.setOwnerName(req.getOwnerName().trim());
        booking.setOwnerMobile(req.getOwnerMobile().trim());
        booking.setVehicleCategory(VehicleCategory.FOUR_WHEELER);
        booking.setVehicleModel(req.getVehicleModel().trim());
        booking.setVehicleNumber(normalizedVehicle);
        booking.setBookingType(BookingType.ADVANCE);
        booking.setStatus(BookingStatus.RESERVED);
        booking.setScheduledStart(scheduledStart);
        booking.setScheduledEnd(scheduledEnd);
        booking.setEffectiveStart(scheduledStart.minusMinutes(buffer));
        booking.setEffectiveEnd(scheduledEnd.plusMinutes(buffer));
        booking.setBookedHours(req.getDurationHours());
        booking.setHourlyRate(hourlyRate);
        booking.setReservationFee(reservationFee);
        booking.setEstimatedAmount(estimatedAmount);

        Booking saved = bookingRepository.save(booking);
        return toBookingResponse(saved, config,
                String.format("Advance Reservation confirmed at Slot %s for %s - %s.",
                        chosenSlot.getSlotNumber(),
                        scheduledStart.format(TIME_FMT),
                        scheduledEnd.format(TIME_FMT)));
    }

    /**
     * Customer / Gate Check-In via Booking ID:
     *   - Marks RESERVED booking as CHECKED_IN and sets the slot status to OCCUPIED.
     */
    @Transactional
    public BookingResponse checkInByBookingCode(String bookingCode) {
        PricingConfig config = pricingService.getActiveConfig();
        LocalDateTime now = LocalDateTime.now();

        Booking booking = bookingRepository.findByBookingCodeIgnoreCase(bookingCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Booking ID not found: " + bookingCode));

        // Lock slot row before changing slot/booking state
        ParkingSlot slot = slotRepository.findBySlotNumberForUpdate(booking.getSlot().getSlotNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));

        if (booking.getStatus() == BookingStatus.CHECKED_IN) {
            throw new ParkingConflictException("Booking " + booking.getBookingCode() + " is already checked in.");
        }
        if (booking.getStatus() != BookingStatus.RESERVED) {
            throw new ParkingConflictException(
                    "Cannot check in booking " + booking.getBookingCode() + " because its status is " + booking.getStatus() + ".");
        }

        if (slot.getStatus() == SlotStatus.OCCUPIED) {
            throw new ParkingConflictException(
                    "Slot " + slot.getSlotNumber() + " is currently occupied by an earlier vehicle. Please wait for exit.");
        }
        if (slot.getStatus() == SlotStatus.MAINTENANCE) {
            throw new ParkingConflictException("Slot " + slot.getSlotNumber() + " is currently under maintenance.");
        }

        booking.setStatus(BookingStatus.CHECKED_IN);
        booking.setActualEntryTime(now);
        slot.setStatus(SlotStatus.OCCUPIED);

        slotRepository.save(slot);
        Booking saved = bookingRepository.save(booking);

        return toBookingResponse(saved, config,
                "Check-in successful! Slot " + slot.getSlotNumber() + " is now OCCUPIED. Enjoy your visit.");
    }

    /**
     * Vehicle Exit & Final Settlement:
     *   - Accepts either Booking/Ticket ID (WLK-... / RES-...) or Vehicle Number (e.g. MH12AB1234).
     *   - Computes final fee (including any overstay hours), frees the slot, and records in parking_history.
     */
    @Transactional
    public BookingResponse exitVehicle(String codeOrVehicleNumber) {
        PricingConfig config = pricingService.getActiveConfig();
        LocalDateTime now = LocalDateTime.now();
        String query = codeOrVehicleNumber.trim();

        Booking booking = bookingRepository.findByBookingCodeIgnoreCase(query)
                .filter(b -> b.getStatus() == BookingStatus.CHECKED_IN)
                .orElseGet(() -> bookingRepository
                        .findByVehicleNumberIgnoreCaseAndStatusInOrderByScheduledStartDesc(
                                query, List.of(BookingStatus.CHECKED_IN))
                        .stream()
                        .findFirst()
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "No currently parked (CHECKED_IN) vehicle found for: " + query)));

        ParkingSlot slot = slotRepository.findBySlotNumberForUpdate(booking.getSlot().getSlotNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));

        LocalDateTime entryTime = booking.getActualEntryTime() != null
                ? booking.getActualEntryTime()
                : booking.getScheduledStart();

        int finalFee = pricingService.calculateFinalExitFee(booking, now, config);
        int billableHours = pricingService.calculateBillableHours(entryTime, now, config);
        long actualMinutes = Math.max(1, Duration.between(entryTime, now).toMinutes());

        booking.setActualExitTime(now);
        booking.setFinalAmount(finalFee);
        booking.setStatus(BookingStatus.COMPLETED);

        if (slot.getStatus() != SlotStatus.MAINTENANCE) {
            slot.setStatus(SlotStatus.AVAILABLE);
        }

        slotRepository.save(slot);
        Booking saved = bookingRepository.save(booking);

        String durationText = String.format("%d hour(s) [%d min]",
                booking.getBookingType() == BookingType.ADVANCE && booking.getBookedHours() != null
                        ? Math.max(booking.getBookedHours(), billableHours)
                        : billableHours,
                actualMinutes);

        saveToHistory(saved, entryTime, now, durationText, finalFee, 0);

        return toBookingResponse(saved, config,
                String.format("Vehicle exited from Slot %s. Total Fee: ₹%d (%s).",
                        slot.getSlotNumber(), finalFee, durationText));
    }

    /**
     * Cancel an Advance Reservation:
     *   - Free cancellation (>= 1 hour before arrival): 100% refund, ₹0 kept, slot instantly freed.
     *   - Late cancellation (< 1 hour before arrival): No refund, fee forfeited, slot instantly freed.
     */
    @Transactional
    public BookingResponse cancelBooking(String bookingCode) {
        PricingConfig config = pricingService.getActiveConfig();
        LocalDateTime now = LocalDateTime.now();

        Booking booking = bookingRepository.findByBookingCodeIgnoreCase(bookingCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Booking ID not found: " + bookingCode));

        if (booking.getStatus() != BookingStatus.RESERVED) {
            throw new ParkingConflictException(
                    "Only RESERVED bookings can be cancelled. Current status: " + booking.getStatus());
        }

        ParkingSlot slot = slotRepository.findBySlotNumberForUpdate(booking.getSlot().getSlotNumber())
                .orElseThrow(() -> new ResourceNotFoundException("Slot not found"));

        LocalDateTime freeCutoff = booking.getScheduledStart()
                .minusMinutes(config.getFreeCancelCutoffMinutes());

        boolean eligibleForRefund = !now.isAfter(freeCutoff);
        int refund = eligibleForRefund ? booking.getEstimatedAmount() : 0;
        int retainedFee = eligibleForRefund ? 0 : booking.getEstimatedAmount();

        booking.setStatus(BookingStatus.CANCELLED);
        booking.setActualExitTime(now);
        booking.setRefundAmount(refund);
        booking.setFinalAmount(retainedFee);

        if (slot.getStatus() != SlotStatus.MAINTENANCE) {
            slot.setStatus(SlotStatus.AVAILABLE);
        }

        slotRepository.save(slot);
        Booking saved = bookingRepository.save(booking);

        saveToHistory(saved, booking.getScheduledStart(), now,
                eligibleForRefund ? "Cancelled (Free)" : "Cancelled (Late - No Refund)",
                retainedFee, refund);

        String msg = eligibleForRefund
                ? String.format("Booking %s cancelled before %d-min cutoff. Full refund: ₹%d. Slot %s is now available.",
                        saved.getBookingCode(), config.getFreeCancelCutoffMinutes(), refund, slot.getSlotNumber())
                : String.format("Booking %s cancelled within %d-min cutoff. No refund (₹%d forfeited). Slot %s is now available.",
                        saved.getBookingCode(), config.getFreeCancelCutoffMinutes(), retainedFee, slot.getSlotNumber());

        return toBookingResponse(saved, config, msg);
    }

    @Transactional(readOnly = true)
    public BookingResponse findByBookingCode(String bookingCode) {
        PricingConfig config = pricingService.getActiveConfig();
        Booking booking = bookingRepository.findByBookingCodeIgnoreCase(bookingCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found: " + bookingCode));
        return toBookingResponse(booking, config, "Booking details retrieved.");
    }

    /**
     * Searches for an active (CHECKED_IN or RESERVED) booking by Vehicle Number or Booking ID.
     * Used on the Admin 'Vehicle Search' screen to locate where a vehicle is parked.
     */
    @Transactional(readOnly = true)
    public BookingResponse searchActiveVehicle(String query) {
        PricingConfig config = pricingService.getActiveConfig();
        String normalized = normalizeVehicleNumber(query);

        Booking booking = bookingRepository.findByBookingCodeIgnoreCase(query.trim())
                .filter(b -> ACTIVE_STATUSES.contains(b.getStatus()))
                .orElseGet(() -> bookingRepository
                        .findByVehicleNumberIgnoreCaseAndStatusInOrderByScheduledStartDesc(normalized, ACTIVE_STATUSES)
                        .stream()
                        .findFirst()
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "No active parked or reserved vehicle found for: " + query)));

        return toBookingResponse(booking, config,
                "Vehicle located at Floor " + booking.getSlot().getFloorNumber() +
                        ", Slot " + booking.getSlot().getSlotNumber() + ".");
    }

    /**
     * Calculates a read-only Exit Fare Preview (without modifying the DB) so the Admin Exit Gate
     * screen can display arrival time, duration, and exact fare before clicking 'Confirm and Exit'.
     */
    @Transactional(readOnly = true)
    public ExitPreviewResponse previewExitFare(String codeOrVehicleNumber) {
        PricingConfig config = pricingService.getActiveConfig();
        LocalDateTime now = LocalDateTime.now();
        String trimmed = codeOrVehicleNumber.trim();
        String normalizedVehicle = normalizeVehicleNumber(trimmed);

        Booking booking = bookingRepository.findByBookingCodeIgnoreCase(trimmed)
                .filter(b -> b.getStatus() == BookingStatus.CHECKED_IN)
                .orElseGet(() -> bookingRepository
                        .findByVehicleNumberIgnoreCaseAndStatusInOrderByScheduledStartDesc(
                                normalizedVehicle, List.of(BookingStatus.CHECKED_IN))
                        .stream()
                        .findFirst()
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "No currently parked (CHECKED_IN) vehicle found for: " + codeOrVehicleNumber)));

        LocalDateTime arrivalTime = booking.getActualEntryTime() != null
                ? booking.getActualEntryTime()
                : booking.getScheduledStart();

        long parkedMinutes = Math.max(1, Duration.between(arrivalTime, now).toMinutes());
        int actualHours = pricingService.calculateBillableHours(arrivalTime, now, config);
        int billableHours = (booking.getBookingType() == BookingType.ADVANCE && booking.getBookedHours() != null)
                ? Math.max(booking.getBookedHours(), actualHours)
                : actualHours;
        int totalFare = pricingService.calculateFinalExitFee(booking, now, config);

        String breakdown = (booking.getBookingType() == BookingType.ADVANCE)
                ? String.format("₹%d (Reservation Fee) + (%d billable hr%s × ₹%d/hr) = ₹%d",
                        booking.getReservationFee(), billableHours, billableHours > 1 ? "s" : "",
                        booking.getHourlyRate(), totalFare)
                : String.format("%d billable hr%s × ₹%d/hr = ₹%d",
                        billableHours, billableHours > 1 ? "s" : "",
                        booking.getHourlyRate(), totalFare);

        ExitPreviewResponse preview = new ExitPreviewResponse();
        preview.setBookingCode(booking.getBookingCode());
        preview.setSlotNumber(booking.getSlot().getSlotNumber());
        preview.setFloorNumber(booking.getSlot().getFloorNumber());
        preview.setOwnerName(booking.getOwnerName());
        preview.setOwnerMobile(booking.getOwnerMobile());
        preview.setVehicleCategory(booking.getVehicleCategory());
        preview.setVehicleModel(booking.getVehicleModel());
        preview.setVehicleNumber(booking.getVehicleNumber());
        preview.setBookingType(booking.getBookingType());
        preview.setStatus(booking.getStatus());
        preview.setArrivalTime(arrivalTime);
        preview.setPreviewExitTime(now);
        preview.setParkedMinutes(parkedMinutes);
        preview.setBillableHours(billableHours);
        preview.setHourlyRate(booking.getHourlyRate());
        preview.setReservationFee(booking.getReservationFee());
        preview.setTotalFare(totalFare);
        preview.setFareBreakdown(breakdown);
        return preview;
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> getAllBookings(String statusFilter) {
        PricingConfig config = pricingService.getActiveConfig();
        List<Booking> list = bookingRepository.findAllByOrderByCreatedAtDesc();
        if (statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter)) {
            BookingStatus target = BookingStatus.valueOf(statusFilter.trim().toUpperCase());
            list = list.stream().filter(b -> b.getStatus() == target).toList();
        }
        return list.stream().map(b -> toBookingResponse(b, config, null)).toList();
    }

    /**
     * Computes live Admin Dashboard metrics from MySQL tables.
     */
    @Transactional(readOnly = true)
    public DashboardSummaryResponse getDashboardSummary() {
        var liveSlots = slotService.getAllSlotsWithLiveStatus();
        LocalDate today = LocalDate.now();
        Integer todayRevenue = historyRepository.sumRevenueByDate(today);
        List<ParkingHistory> todayHistory = historyRepository.findByRecordDateOrderByExitTimeAsc(today);

        DashboardSummaryResponse summary = new DashboardSummaryResponse();
        summary.setTotalSlots(liveSlots.size());
        summary.setAvailableSlots(liveSlots.stream().filter(s -> s.getStatus() == SlotStatus.AVAILABLE).count());
        summary.setReservedSlots(liveSlots.stream().filter(s -> s.getStatus() == SlotStatus.RESERVED).count());
        summary.setOccupiedSlots(liveSlots.stream().filter(s -> s.getStatus() == SlotStatus.OCCUPIED).count());
        summary.setMaintenanceSlots(liveSlots.stream().filter(s -> s.getStatus() == SlotStatus.MAINTENANCE).count());

        summary.setTwoWheelerTotal(liveSlots.stream()
                .filter(s -> s.getVehicleCategory() == VehicleCategory.TWO_WHEELER).count());
        summary.setTwoWheelerAvailable(liveSlots.stream()
                .filter(s -> s.getVehicleCategory() == VehicleCategory.TWO_WHEELER && s.getStatus() == SlotStatus.AVAILABLE).count());

        summary.setFourWheelerTotal(liveSlots.stream()
                .filter(s -> s.getVehicleCategory() == VehicleCategory.FOUR_WHEELER).count());
        summary.setFourWheelerAvailable(liveSlots.stream()
                .filter(s -> s.getVehicleCategory() == VehicleCategory.FOUR_WHEELER && s.getStatus() == SlotStatus.AVAILABLE).count());
        summary.setReservableFourWheelerTotal(liveSlots.stream()
                .filter(s -> s.getVehicleCategory() == VehicleCategory.FOUR_WHEELER && s.isReservable()).count());

        List<Booking> allBookings = bookingRepository.findAllByOrderByCreatedAtDesc();
        summary.setActiveReservedBookings(allBookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.RESERVED).count());
        summary.setActiveCheckedInVehicles(allBookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.CHECKED_IN).count());
        summary.setTodayRevenue(todayRevenue != null ? todayRevenue : 0);
        summary.setTodayCompletedOrSettledCount(todayHistory.size());
        return summary;
    }

    // =========================================================================
    // Private Helpers (Locking, Validation, History Recording)
    // =========================================================================

    private ParkingSlot selectAndLockReservableSlot(String requestedSlotNumber,
                                                    LocalDateTime scheduledStart,
                                                    LocalDateTime scheduledEnd,
                                                    PricingConfig config) {
        if (requestedSlotNumber != null && !requestedSlotNumber.isBlank()) {
            ParkingSlot slot = slotRepository.findBySlotNumberForUpdate(requestedSlotNumber.trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Slot not found: " + requestedSlotNumber));

            if (!slot.isReservable() || slot.getVehicleCategory() != VehicleCategory.FOUR_WHEELER) {
                throw new BadRequestException("Slot " + slot.getSlotNumber() +
                        " is reserved for Walk-In parking. Advance reservations are only allowed on slots A101-A103 and B101-B103.");
            }
            if (slot.getStatus() == SlotStatus.MAINTENANCE) {
                throw new ParkingConflictException("Slot " + slot.getSlotNumber() + " is currently under MAINTENANCE.");
            }

            List<Booking> overlaps = bookingRepository.findOverlappingBookingsForSlot(
                    slot.getId(), ACTIVE_STATUSES, scheduledStart, scheduledEnd);
            if (!overlaps.isEmpty()) {
                Booking conflict = overlaps.get(0);
                throw new ParkingConflictException(String.format(
                        "Slot %s is already booked during %s - %s (including %d-min buffer: %s - %s). Please pick another slot or time.",
                        slot.getSlotNumber(),
                        conflict.getScheduledStart().format(TIME_FMT),
                        conflict.getScheduledEnd() != null ? conflict.getScheduledEnd().format(TIME_FMT) : "Active",
                        config.getBufferMinutes(),
                        conflict.getEffectiveStart().format(TIME_FMT),
                        conflict.getEffectiveEnd() != null ? conflict.getEffectiveEnd().format(TIME_FMT) : "Active"));
            }
            return slot;
        }

        // Auto-pick: lock all active reservable slots (A101-A103, B101-B103) and choose the first conflict-free one
        List<ParkingSlot> reservableSlots = slotRepository.findActiveReservableSlotsForUpdate(VehicleCategory.FOUR_WHEELER);
        for (ParkingSlot candidate : reservableSlots) {
            List<Booking> overlaps = bookingRepository.findOverlappingBookingsForSlot(
                    candidate.getId(), ACTIVE_STATUSES, scheduledStart, scheduledEnd);
            if (overlaps.isEmpty()) {
                return candidate;
            }
        }

        throw new ParkingConflictException(
                "All 6 Advance Reservation slots are full for " + scheduledStart.format(TIME_FMT) +
                        " - " + scheduledEnd.format(TIME_FMT) + " (including 30-min buffer). Please select another time or use Walk-In parking.");
    }

    private void ensureVehicleNotCurrentlyParked(String vehicleNumber) {
        List<Booking> active = bookingRepository.findByVehicleNumberIgnoreCaseAndStatusInOrderByScheduledStartDesc(
                vehicleNumber, List.of(BookingStatus.CHECKED_IN));
        if (!active.isEmpty()) {
            throw new ParkingConflictException(
                    "Vehicle " + vehicleNumber + " is already parked at Slot " + active.get(0).getSlot().getSlotNumber() + ".");
        }
    }

    private void validateWithinOperatingHours(LocalDateTime time, PricingConfig config) {
        int hour = time.getHour();
        if (hour < config.getOpeningHour() || hour >= config.getClosingHour()) {
            throw new BadRequestException(String.format(
                    "Mall parking is currently closed. Operating hours are %02d:00 to %02d:00.",
                    config.getOpeningHour(), config.getClosingHour()));
        }
    }

    private void validateReservationWindow(LocalDateTime start, LocalDateTime end, PricingConfig config) {
        LocalDate today = LocalDate.now();
        LocalDateTime openTime = today.atTime(config.getOpeningHour(), 0);
        LocalDateTime closeTime = config.getClosingHour() == 24
                ? today.plusDays(1).atStartOfDay()
                : today.atTime(config.getClosingHour(), 0);

        if (start.isBefore(openTime) || end.isAfter(closeTime)) {
            throw new BadRequestException(String.format(
                    "Same-day reservations must fall within mall operating hours (%02d:00 - %02d:00).",
                    config.getOpeningHour(), config.getClosingHour()));
        }
    }

    private void saveToHistory(Booking booking,
                               LocalDateTime entryTime,
                               LocalDateTime exitTime,
                               String durationText,
                               int totalFee,
                               int refundAmount) {
        ParkingHistory history = new ParkingHistory();
        history.setTicketId(booking.getBookingCode());
        history.setOwnerName(booking.getOwnerName());
        history.setVehicleType(booking.getVehicleCategory().name());
        history.setVehicleNumber(booking.getVehicleNumber());
        history.setEntryTime(entryTime);
        history.setExitTime(exitTime);
        history.setParkingDuration(durationText);
        history.setTotalFee(totalFee);
        history.setSlotNumber(booking.getSlot().getSlotNumber());
        history.setBookingType(booking.getBookingType().name());
        history.setStatus(booking.getStatus().name());
        history.setRefundAmount(refundAmount);
        history.setRecordDate(LocalDate.now());
        historyRepository.save(history);
    }

    private String normalizeVehicleNumber(String raw) {
        return raw.trim().toUpperCase().replaceAll("\\s+", "");
    }

    private String generateBookingCode(String prefix) {
        String timeToken = Long.toString(System.currentTimeMillis(), 36).toUpperCase();
        int seq = 100 + (CODE_SEQUENCE.incrementAndGet() % 900);
        return prefix + "-" + timeToken + "-" + seq; // ~16 chars (fits varchar(20))
    }

    private BookingResponse toBookingResponse(Booking b, PricingConfig config, String message) {
        BookingResponse res = new BookingResponse();
        res.setId(b.getId());
        res.setBookingCode(b.getBookingCode());
        res.setSlotNumber(b.getSlot().getSlotNumber());
        res.setFloorNumber(b.getSlot().getFloorNumber());
        res.setOwnerName(b.getOwnerName());
        res.setOwnerMobile(b.getOwnerMobile());
        res.setVehicleCategory(b.getVehicleCategory());
        res.setVehicleModel(b.getVehicleModel());
        res.setVehicleNumber(b.getVehicleNumber());
        res.setBookingType(b.getBookingType());
        res.setStatus(b.getStatus());
        res.setScheduledStart(b.getScheduledStart());
        res.setScheduledEnd(b.getScheduledEnd());
        res.setEffectiveStart(b.getEffectiveStart());
        res.setEffectiveEnd(b.getEffectiveEnd());
        res.setActualEntryTime(b.getActualEntryTime());
        res.setActualExitTime(b.getActualExitTime());
        res.setBookedHours(b.getBookedHours());
        res.setHourlyRate(b.getHourlyRate());
        res.setReservationFee(b.getReservationFee());
        res.setEstimatedAmount(b.getEstimatedAmount());
        res.setFinalAmount(b.getFinalAmount());
        res.setRefundAmount(b.getRefundAmount());

        boolean freeCancel = b.getStatus() == BookingStatus.RESERVED &&
                !LocalDateTime.now().isAfter(b.getScheduledStart().minusMinutes(config.getFreeCancelCutoffMinutes()));
        res.setFreeCancellationAvailable(freeCancel);
        res.setMessage(message);
        return res;
    }
}
