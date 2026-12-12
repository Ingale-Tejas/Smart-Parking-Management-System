package com.smartparking.controller;

import com.smartparking.dto.PriceEstimateResponse;
import com.smartparking.entity.PricingConfig;
import com.smartparking.entity.enums.BookingType;
import com.smartparking.service.PricingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * REST API endpoints for viewing transparent Dynamic Pricing rules and calculating
 * pre-booking fee estimates.
 */
@RestController
@RequestMapping("/api/pricing")
public class PricingController {

    private final PricingService pricingService;

    public PricingController(PricingService pricingService) {
        this.pricingService = pricingService;
    }

    @GetMapping("/rules")
    public ResponseEntity<PricingConfig> getPricingRules() {
        return ResponseEntity.ok(pricingService.getActiveConfig());
    }

    @GetMapping("/estimate")
    public ResponseEntity<PriceEstimateResponse> estimatePrice(
            @RequestParam(defaultValue = "ADVANCE") BookingType bookingType,
            @RequestParam(required = false) String arrivalTime,
            @RequestParam(defaultValue = "1") int durationHours) {

        LocalDateTime targetTime = (arrivalTime != null && !arrivalTime.isBlank())
                ? LocalDate.now().atTime(LocalTime.parse(arrivalTime.trim()))
                : LocalDateTime.now();

        return ResponseEntity.ok(pricingService.calculateEstimate(bookingType, targetTime, durationHours));
    }
}
