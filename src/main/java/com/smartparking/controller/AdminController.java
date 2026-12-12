package com.smartparking.controller;

import com.smartparking.dto.*;
import com.smartparking.entity.ParkingHistory;
import com.smartparking.entity.PricingConfig;
import com.smartparking.entity.enums.SlotStatus;
import com.smartparking.repository.ParkingHistoryRepository;
import com.smartparking.service.BookingService;
import com.smartparking.service.ParkingSlotService;
import com.smartparking.service.PricingService;
import com.smartparking.service.ReportService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/**
 * REST API endpoints for Admin Dashboard operations:
 *   - Live slot & revenue summary
 *   - Slot creation & MAINTENANCE status management
 *   - Dynamic pricing & rule updates
 *   - End-of-Day report generation & Notepad .txt download
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final BookingService bookingService;
    private final ParkingSlotService slotService;
    private final PricingService pricingService;
    private final ReportService reportService;
    private final ParkingHistoryRepository historyRepository;

    public AdminController(BookingService bookingService,
                           ParkingSlotService slotService,
                           PricingService pricingService,
                           ReportService reportService,
                           ParkingHistoryRepository historyRepository) {
        this.bookingService = bookingService;
        this.slotService = slotService;
        this.pricingService = pricingService;
        this.reportService = reportService;
        this.historyRepository = historyRepository;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<DashboardSummaryResponse> getDashboardSummary() {
        return ResponseEntity.ok(bookingService.getDashboardSummary());
    }

    @PatchMapping("/slots/{slotNumber}/status")
    public ResponseEntity<SlotResponse> updateSlotStatus(
            @PathVariable String slotNumber,
            @RequestParam SlotStatus status) {
        return ResponseEntity.ok(slotService.updateSlotStatus(slotNumber, status));
    }

    @PostMapping("/slots")
    public ResponseEntity<SlotResponse> createSlot(@Valid @RequestBody SlotCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(slotService.createSlot(request));
    }

    @PutMapping("/pricing")
    public ResponseEntity<PricingConfig> updatePricingConfig(@Valid @RequestBody PricingConfigRequest request) {
        return ResponseEntity.ok(pricingService.updateConfig(request));
    }

    @GetMapping("/reports/daily")
    public ResponseEntity<DailyReportResponse> getDailyReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(reportService.generateDailyReport(date));
    }

    @GetMapping("/reports/daily/download")
    public ResponseEntity<byte[]> downloadDailyReportTxt(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        DailyReportResponse report = reportService.generateDailyReport(date);
        String filename = "parking_report_" + report.getReportDate() + ".txt";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.TEXT_PLAIN)
                .body(report.getReportText().getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/history")
    public ResponseEntity<List<ParkingHistory>> getHistory() {
        return ResponseEntity.ok(historyRepository.findAllByOrderByExitTimeDesc());
    }
}
