package com.smartparking.controller;

import com.smartparking.dto.AdvanceBookingRequest;
import com.smartparking.dto.BookingResponse;
import com.smartparking.dto.ExitPreviewResponse;
import com.smartparking.dto.WalkInRequest;
import com.smartparking.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API endpoints for Walk-In entry, Advance Reservations, Check-In, Exit, and Cancellations.
 * All business rules (locking, 30-min buffer, pricing, refunds) live in BookingService.
 */
@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping("/walk-in")
    public ResponseEntity<BookingResponse> createWalkIn(@Valid @RequestBody WalkInRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(bookingService.createWalkInEntry(request));
    }

    @PostMapping("/advance")
    public ResponseEntity<BookingResponse> createAdvanceReservation(@Valid @RequestBody AdvanceBookingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(bookingService.createAdvanceReservation(request));
    }

    @PostMapping("/{bookingCode}/check-in")
    public ResponseEntity<BookingResponse> checkIn(@PathVariable String bookingCode) {
        return ResponseEntity.ok(bookingService.checkInByBookingCode(bookingCode));
    }

    @PostMapping("/{codeOrVehicle}/exit")
    public ResponseEntity<BookingResponse> exitVehicle(@PathVariable String codeOrVehicle) {
        return ResponseEntity.ok(bookingService.exitVehicle(codeOrVehicle));
    }

    @PostMapping("/{bookingCode}/cancel")
    public ResponseEntity<BookingResponse> cancelBooking(@PathVariable String bookingCode) {
        return ResponseEntity.ok(bookingService.cancelBooking(bookingCode));
    }

    @GetMapping("/search")
    public ResponseEntity<BookingResponse> searchActiveVehicle(@RequestParam String query) {
        return ResponseEntity.ok(bookingService.searchActiveVehicle(query));
    }

    @GetMapping("/exit-preview")
    public ResponseEntity<ExitPreviewResponse> previewExitFare(@RequestParam String query) {
        return ResponseEntity.ok(bookingService.previewExitFare(query));
    }

    @GetMapping("/{bookingCode}")
    public ResponseEntity<BookingResponse> getByBookingCode(@PathVariable String bookingCode) {
        return ResponseEntity.ok(bookingService.findByBookingCode(bookingCode));
    }

    @GetMapping
    public ResponseEntity<List<BookingResponse>> getAllBookings(
            @RequestParam(required = false, defaultValue = "ALL") String status) {
        return ResponseEntity.ok(bookingService.getAllBookings(status));
    }
}
