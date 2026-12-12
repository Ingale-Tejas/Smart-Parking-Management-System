package com.smartparking.service;

import com.smartparking.dto.ReservableSlotStatusResponse;
import com.smartparking.dto.SlotCreateRequest;
import com.smartparking.dto.SlotResponse;
import com.smartparking.entity.Booking;
import com.smartparking.entity.ParkingSlot;
import com.smartparking.entity.enums.BookingStatus;
import com.smartparking.entity.enums.SlotStatus;
import com.smartparking.entity.enums.VehicleCategory;
import com.smartparking.exception.BadRequestException;
import com.smartparking.exception.ParkingConflictException;
import com.smartparking.exception.ResourceNotFoundException;
import com.smartparking.repository.BookingRepository;
import com.smartparking.repository.ParkingSlotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Manages parking slots, live status calculation (Available / Reserved / Occupied / Maintenance),
 * and availability lookup for the 5 dedicated Advance Reservation slots.
 */
@Service
public class ParkingSlotService {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final List<BookingStatus> ACTIVE_STATUSES =
            List.of(BookingStatus.RESERVED, BookingStatus.CHECKED_IN);

    private final ParkingSlotRepository slotRepository;
    private final BookingRepository bookingRepository;

    public ParkingSlotService(ParkingSlotRepository slotRepository,
                              BookingRepository bookingRepository) {
        this.slotRepository = slotRepository;
        this.bookingRepository = bookingRepository;
    }

    /**
     * Returns all parking slots with real-time status computed from MySQL 'parking_slots'
     * and active/upcoming 'bookings' for today.
     */
    @Transactional(readOnly = true)
    public List<SlotResponse> getAllSlotsWithLiveStatus() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        LocalDateTime endOfDay = LocalDate.now().atTime(LocalTime.MAX);

        List<ParkingSlot> slots = slotRepository.findAllByOrderByFloorNumberAscSlotNumberAsc();
        List<Booking> activeTodayBookings = bookingRepository
                .findByStatusInAndScheduledStartBetweenOrderByScheduledStartAsc(
                        ACTIVE_STATUSES, startOfDay.minusHours(1), endOfDay);

        // Group active bookings by slot ID for quick lookup without N+1 queries
        Map<Long, List<Booking>> bookingsBySlot = activeTodayBookings.stream()
                .collect(Collectors.groupingBy(b -> b.getSlot().getId()));

        return slots.stream()
                .map(slot -> mapToSlotResponse(slot, bookingsBySlot.getOrDefault(slot.getId(), List.of()), now))
                .toList();
    }

    /**
     * Returns only the 5 reservable Four-Wheeler slots along with whether each is free
     * for a requested [arrivalTime, arrivalTime + durationHours] window today.
     */
    @Transactional(readOnly = true)
    public List<SlotResponse> getAvailableReservableSlotsForWindow(LocalDateTime reqStart, LocalDateTime reqEnd) {
        List<ParkingSlot> reservableSlots = slotRepository
                .findByVehicleCategoryAndReservableTrueOrderByFloorNumberAscSlotNumberAsc(VehicleCategory.FOUR_WHEELER);

        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        LocalDateTime endOfDay = LocalDate.now().atTime(LocalTime.MAX);

        return reservableSlots.stream()
                .filter(slot -> slot.getStatus() != SlotStatus.MAINTENANCE)
                .filter(slot -> bookingRepository.findOverlappingBookingsForSlot(
                        slot.getId(), ACTIVE_STATUSES, reqStart, reqEnd).isEmpty())
                .map(slot -> {
                    List<Booking> dayBookings = bookingRepository
                            .findBySlotIdAndStatusInAndScheduledStartBetweenOrderByScheduledStartAsc(
                                    slot.getId(), ACTIVE_STATUSES, startOfDay, endOfDay);
                    return mapToSlotResponse(slot, dayBookings, LocalDateTime.now());
                })
                .toList();
    }

    /**
     * Returns ALL 6 reservable slots (A101-A103, B101-B103) with a clear boolean flag:
     *   available = true  -> Green block (can be clicked & booked)
     *   available = false -> Red block (already booked for this time/buffer or under maintenance)
     */
    @Transactional(readOnly = true)
    public List<ReservableSlotStatusResponse> getAllReservableSlotStatusesForWindow(LocalDateTime reqStart, LocalDateTime reqEnd) {
        List<ParkingSlot> reservableSlots = slotRepository
                .findByVehicleCategoryAndReservableTrueOrderByFloorNumberAscSlotNumberAsc(VehicleCategory.FOUR_WHEELER);

        return reservableSlots.stream().map(slot -> {
            if (slot.getStatus() == SlotStatus.MAINTENANCE) {
                return new ReservableSlotStatusResponse(
                        slot.getSlotNumber(), slot.getFloorNumber(), false, "MAINTENANCE", "Under Maintenance");
            }
            List<Booking> overlaps = bookingRepository.findOverlappingBookingsForSlot(
                    slot.getId(), ACTIVE_STATUSES, reqStart, reqEnd);
            if (!overlaps.isEmpty()) {
                Booking b = overlaps.get(0);
                String endStr = b.getScheduledEnd() != null ? b.getScheduledEnd().format(TIME_FMT) : "Active";
                String info = String.format("Booked %s-%s (Buffer %s-%s)",
                        b.getScheduledStart().format(TIME_FMT),
                        endStr,
                        b.getEffectiveStart().format(TIME_FMT),
                        b.getEffectiveEnd() != null ? b.getEffectiveEnd().format(TIME_FMT) : "Active");
                return new ReservableSlotStatusResponse(
                        slot.getSlotNumber(), slot.getFloorNumber(), false, "BOOKED", info);
            }
            return new ReservableSlotStatusResponse(
                    slot.getSlotNumber(), slot.getFloorNumber(), true, "AVAILABLE", null);
        }).toList();
    }

    /**
     * Admin: Toggle slot between AVAILABLE and MAINTENANCE.
     * Prevents putting a slot into maintenance while a vehicle is parked or reserved in it.
     */
    @Transactional
    public SlotResponse updateSlotStatus(String slotNumber, SlotStatus newStatus) {
        if (newStatus != SlotStatus.AVAILABLE && newStatus != SlotStatus.MAINTENANCE) {
            throw new BadRequestException("Admin can only set slot status to AVAILABLE or MAINTENANCE manually.");
        }

        ParkingSlot slot = slotRepository.findBySlotNumberForUpdate(slotNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Parking slot not found: " + slotNumber));

        if (newStatus == SlotStatus.MAINTENANCE) {
            // Do not disable a slot if a vehicle is currently checked in or reserved
            boolean hasActiveBooking = !bookingRepository
                    .findBySlotIdAndStatusInAndScheduledStartBetweenOrderByScheduledStartAsc(
                            slot.getId(), ACTIVE_STATUSES,
                            LocalDate.now().minusDays(1).atStartOfDay(),
                            LocalDate.now().plusDays(1).atTime(LocalTime.MAX))
                    .isEmpty();

            if (slot.getStatus() == SlotStatus.OCCUPIED || hasActiveBooking) {
                throw new ParkingConflictException(
                        "Cannot set slot " + slot.getSlotNumber() + " to MAINTENANCE while it has an active booking or parked vehicle.");
            }
        }

        slot.setStatus(newStatus);
        ParkingSlot saved = slotRepository.save(slot);
        return mapToSlotResponse(saved, List.of(), LocalDateTime.now());
    }

    /**
     * Admin: Add a new parking slot dynamically to MySQL.
     */
    @Transactional
    public SlotResponse createSlot(SlotCreateRequest req) {
        String normalizedCode = req.getSlotNumber().trim().toUpperCase();
        if (slotRepository.existsBySlotNumberIgnoreCase(normalizedCode)) {
            throw new ParkingConflictException("Slot " + normalizedCode + " already exists.");
        }
        if (req.isReservable() && req.getVehicleCategory() != VehicleCategory.FOUR_WHEELER) {
            throw new BadRequestException("Advance reservation is currently supported only for FOUR_WHEELER slots.");
        }

        ParkingSlot slot = new ParkingSlot(
                normalizedCode,
                req.getFloorNumber(),
                req.getVehicleCategory(),
                req.isReservable(),
                SlotStatus.AVAILABLE);

        ParkingSlot saved = slotRepository.save(slot);
        return mapToSlotResponse(saved, List.of(), LocalDateTime.now());
    }

    private SlotResponse mapToSlotResponse(ParkingSlot slot, List<Booking> slotBookings, LocalDateTime now) {
        SlotResponse dto = new SlotResponse();
        dto.setId(slot.getId());
        dto.setSlotNumber(slot.getSlotNumber());
        dto.setFloorNumber(slot.getFloorNumber());
        dto.setVehicleCategory(slot.getVehicleCategory());
        dto.setReservable(slot.isReservable());

        // Determine live status dynamically
        SlotStatus computedStatus = slot.getStatus();
        String activeVehicle = null;
        String activeCode = null;

        if (slot.getStatus() != SlotStatus.MAINTENANCE) {
            // Check for physically parked vehicle first
            Booking checkedIn = slotBookings.stream()
                    .filter(b -> b.getStatus() == BookingStatus.CHECKED_IN)
                    .findFirst()
                    .orElse(null);

            if (checkedIn != null) {
                computedStatus = SlotStatus.OCCUPIED;
                activeVehicle = checkedIn.getVehicleNumber();
                activeCode = checkedIn.getBookingCode();
            } else {
                // Check if a reservation (or its 30-min arrival/departure buffer) covers right now
                Booking activeWindow = slotBookings.stream()
                        .filter(b -> b.getStatus() == BookingStatus.RESERVED)
                        .filter(b -> !now.isBefore(b.getEffectiveStart()) && now.isBefore(b.getEffectiveEnd()))
                        .findFirst()
                        .orElse(null);

                if (activeWindow != null) {
                    computedStatus = SlotStatus.RESERVED;
                    activeVehicle = activeWindow.getVehicleNumber();
                    activeCode = activeWindow.getBookingCode();
                } else {
                    computedStatus = SlotStatus.AVAILABLE;
                }
            }
        }

        dto.setStatus(computedStatus);
        dto.setCurrentVehicleNumber(activeVehicle);
        dto.setCurrentBookingCode(activeCode);

        List<SlotResponse.BookedWindow> windows = slotBookings.stream()
                .map(b -> new SlotResponse.BookedWindow(
                        b.getBookingCode(),
                        b.getScheduledStart().format(TIME_FMT) + " - " +
                                (b.getScheduledEnd() != null ? b.getScheduledEnd().format(TIME_FMT) : "Walk-In"),
                        b.getEffectiveStart().format(TIME_FMT) + " - " +
                                (b.getEffectiveEnd() != null ? b.getEffectiveEnd().format(TIME_FMT) : "Active"),
                        b.getStatus().name()))
                .toList();
        dto.setTodayBookedWindows(windows);
        return dto;
    }
}
