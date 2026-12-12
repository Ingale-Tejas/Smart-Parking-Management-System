package com.smartparking.controller;

import com.smartparking.dto.ReservableSlotStatusResponse;
import com.smartparking.dto.SlotResponse;
import com.smartparking.entity.PricingConfig;
import com.smartparking.exception.BadRequestException;
import com.smartparking.service.ParkingSlotService;
import com.smartparking.service.PricingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * REST API endpoints for viewing parking slot layout and checking availability
 * of the 5 reservable Four-Wheeler slots.
 * Contains no business logic — delegates directly to ParkingSlotService.
 */
@RestController
@RequestMapping("/api/slots")
public class SlotController {

    private final ParkingSlotService slotService;
    private final PricingService pricingService;

    public SlotController(ParkingSlotService slotService, PricingService pricingService) {
        this.slotService = slotService;
        this.pricingService = pricingService;
    }

    @GetMapping
    public ResponseEntity<List<SlotResponse>> getAllSlots() {
        return ResponseEntity.ok(slotService.getAllSlotsWithLiveStatus());
    }

    @GetMapping("/reservable/available")
    public ResponseEntity<List<SlotResponse>> getAvailableReservableSlots(
            @RequestParam String arrivalTime,
            @RequestParam int durationHours) {
        LocalDateTime[] window = parseAndValidateTodayWindow(arrivalTime, durationHours);
        return ResponseEntity.ok(slotService.getAvailableReservableSlotsForWindow(window[0], window[1]));
    }

    /**
     * Returns all 6 reservable slots (A101-A103, B101-B103) with Green (available) vs Red (booked) status
     * for the requested arrival time & duration window.
     */
    @GetMapping("/reservable/status")
    public ResponseEntity<List<ReservableSlotStatusResponse>> getReservableSlotStatuses(
            @RequestParam String arrivalTime,
            @RequestParam int durationHours) {
        LocalDateTime[] window = parseAndValidateTodayWindow(arrivalTime, durationHours);
        return ResponseEntity.ok(slotService.getAllReservableSlotStatusesForWindow(window[0], window[1]));
    }

    private LocalDateTime[] parseAndValidateTodayWindow(String arrivalTime, int durationHours) {
        if (durationHours < 1) {
            throw new BadRequestException("Duration must be at least 1 hour.");
        }
        PricingConfig config = pricingService.getActiveConfig();
        LocalTime time = LocalTime.parse(arrivalTime.trim());
        LocalDateTime reqStart = LocalDate.now().atTime(time);
        LocalDateTime reqEnd = reqStart.plusHours(durationHours);

        LocalDate today = LocalDate.now();
        LocalDateTime openTime = today.atTime(config.getOpeningHour(), 0);
        LocalDateTime closeTime = config.getClosingHour() == 24
                ? today.plusDays(1).atStartOfDay()
                : today.atTime(config.getClosingHour(), 0);

        if (reqStart.isBefore(openTime) || reqEnd.isAfter(closeTime)) {
            throw new BadRequestException(String.format(
                    "Selected window must fall within operating hours (%02d:00 - %02d:00).",
                    config.getOpeningHour(), config.getClosingHour()));
        }
        return new LocalDateTime[]{reqStart, reqEnd};
    }
}
