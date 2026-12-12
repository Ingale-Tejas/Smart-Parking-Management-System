package com.smartparking.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartparking.dto.SlotResponse;
import com.smartparking.entity.PricingConfig;
import com.smartparking.entity.enums.SlotStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Isolated, read-only AI Parking Assistant Service powered by Google Gemini REST API.
 *
 * Key Design Points (Great for Interviews):
 *   1. Read-Only Live Context Injection: Fetches real-time slot counts and pricing rules
 *      from ParkingSlotService & PricingService on every request (never modifies the DB).
 *   2. Zero Extra Maven Dependencies: Uses Java's built-in java.net.http.HttpClient and
 *      Spring Boot's built-in Jackson ObjectMapper.
 *   3. Graceful Local Fallback: If gemini.api.key is not configured, invalid, or offline,
 *      answers accurately using the live MySQL snapshot so the assistant always works.
 */
@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);
    private static final String GEMINI_URL_TEMPLATE =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=%s";
    private static final String PLACEHOLDER_KEY = "YOUR_GEMINI_API_KEY_HERE";
    private static final Pattern HOURS_PATTERN = Pattern.compile("(\\d+)\\s*(?:hr|hrs|hour|hours)\\b", Pattern.CASE_INSENSITIVE);

    private final ParkingSlotService parkingSlotService;
    private final PricingService pricingService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String geminiApiKey;

    public ChatService(ParkingSlotService parkingSlotService,
                       PricingService pricingService,
                       ObjectMapper objectMapper,
                       @Value("${gemini.api.key:YOUR_GEMINI_API_KEY_HERE}") String geminiApiKey) {
        this.parkingSlotService = parkingSlotService;
        this.pricingService = pricingService;
        this.objectMapper = objectMapper;
        this.geminiApiKey = geminiApiKey != null ? geminiApiKey.trim() : "";
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(8))
                .build();
    }

    /**
     * Processes a user question using live MySQL data + Gemini API (with safe local fallback).
     */
    public String askAssistant(String userMessage) {
        LiveParkingSnapshot snapshot = captureLiveSnapshot();

        if (isApiKeyConfigured()) {
            try {
                String geminiReply = callGeminiApi(userMessage, snapshot);
                if (geminiReply != null && !geminiReply.isBlank()) {
                    return geminiReply.trim();
                }
            } catch (Exception ex) {
                log.warn("Gemini API unavailable, using live local fallback: {}", ex.getMessage());
            }
        }

        return buildLocalFallbackReply(userMessage, snapshot);
    }

    private boolean isApiKeyConfigured() {
        return !geminiApiKey.isBlank() && !PLACEHOLDER_KEY.equalsIgnoreCase(geminiApiKey);
    }

    private String callGeminiApi(String userMessage, LiveParkingSnapshot snapshot) throws Exception {
        String systemPrompt = buildSystemInstruction(snapshot);

        // Gemini generateContent REST payload using system_instruction + contents
        Map<String, Object> payload = Map.of(
                "system_instruction", Map.of(
                        "parts", List.of(Map.of("text", systemPrompt))
                ),
                "contents", List.of(
                        Map.of(
                                "role", "user",
                                "parts", List.of(Map.of("text", userMessage))
                        )
                ),
                "generationConfig", Map.of(
                        "temperature", 0.3,
                        "maxOutputTokens", 350
                )
        );

        String requestBody = objectMapper.writeValueAsString(payload);
        String url = String.format(GEMINI_URL_TEMPLATE, URLEncoder.encode(geminiApiKey, StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(12))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("Gemini API returned HTTP " + response.statusCode());
        }

        JsonNode root = objectMapper.readTree(response.body());
        JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");
        return textNode.isMissingNode() ? null : textNode.asText();
    }

    /**
     * Builds a read-only snapshot from MySQL-backed services right now.
     */
    private LiveParkingSnapshot captureLiveSnapshot() {
        List<SlotResponse> slots = parkingSlotService.getAllSlotsWithLiveStatus();
        PricingConfig config = pricingService.getActiveConfig();
        LocalDateTime now = LocalDateTime.now();
        boolean isPeakToday = pricingService.isPeakDay(now, config);
        int currentRate = pricingService.getApplicableHourlyRate(now, config);

        return new LiveParkingSnapshot(slots, config, isPeakToday, currentRate);
    }

    private String buildSystemInstruction(LiveParkingSnapshot s) {
        String bookedWindowsSummary = s.slots.stream()
                .filter(SlotResponse::isReservable)
                .filter(slot -> slot.getTodayBookedWindows() != null && !slot.getTodayBookedWindows().isEmpty())
                .map(slot -> slot.getSlotNumber() + ": " + slot.getTodayBookedWindows().stream()
                        .map(w -> w.getScheduledRange() + " [" + w.getBookingStatus() + "]")
                        .collect(Collectors.joining(", ")))
                .collect(Collectors.joining(" | "));

        if (bookedWindowsSummary.isBlank()) {
            bookedWindowsSummary = "None right now (all 6 reservable slots currently have no active bookings).";
        }

        return String.format("""
                You are the Smart Parking Assistant for a Four-Wheeler Mall Parking & Reservation System.
                Answer concisely, clearly, and politely in plain text (short bullet points or 2-4 sentences).
                Always rely strictly on the LIVE DATABASE SNAPSHOT below—never invent slots, prices, or rules.

                LIVE DATABASE SNAPSHOT (Right Now):
                - Total Slots: %d (Four-Wheeler only across Floor 1 and Floor 2)
                - Available Now: %d | Reserved Now: %d | Occupied Now: %d | Maintenance: %d
                - Floor 1 (A101-A110): %d available out of %d (Free reservable: %s | Free walk-in: %s)
                - Floor 2 (B101-B110): %d available out of %d (Free reservable: %s | Free walk-in: %s)
                - Today's Reservable Slot Bookings: %s

                LIVE PRICING & OPERATIONAL RULES:
                - Today's Rate: ₹%d/hour (%s)
                - Mon-Fri Off-Peak Rate: ₹%d/hour | Sat & Sun Peak Rate: ₹%d/hour
                - Advance Reservation Fee: ₹%d base reservation fee + hourly rate (30-min intervals, min 1 hour)
                - Operating Hours: %02d:00 to %02d:00 (same-day bookings only)
                - Buffer Policy: %d minutes protected before and after every advance reservation
                - Exit Grace & Rounding: %d-minute exit grace, otherwise rounds up to next full hour (min 1 hr)
                - Cancellation Policy: Free cancellation (100%% refund) at least %d minutes before arrival; forfeits fee if within %d minutes
                - How Flows Work:
                  * Customer Tab -> Book Reservation (pick green slot among A101-A103 or B101-B103), View Ticket, Cancel Ticket.
                  * Gate Operator Tab -> Entry Gate (auto-assigns nearest free walk-in slot from A104-A110 / B104-B110) & Exit Gate (calculates final fare).
                """,
                s.totalSlots,
                s.availableCount, s.reservedCount, s.occupiedCount, s.maintenanceCount,
                s.floor1Available, s.floor1Total, s.floor1FreeReservable, s.floor1FreeWalkIn,
                s.floor2Available, s.floor2Total, s.floor2FreeReservable, s.floor2FreeWalkIn,
                bookedWindowsSummary,
                s.currentHourlyRate, s.isPeakToday ? "Weekend Peak Day" : "Weekday Standard Day",
                s.config.getOffPeakHourlyRate(), s.config.getPeakHourlyRate(),
                s.config.getReservationBaseFee(),
                s.config.getOpeningHour(), s.config.getClosingHour(),
                s.config.getBufferMinutes(),
                s.config.getExitGraceMinutes(),
                s.config.getFreeCancelCutoffMinutes(), s.config.getFreeCancelCutoffMinutes()
        );
    }

    /**
     * Accurate offline/fallback response builder using the live MySQL snapshot.
     */
    private String buildLocalFallbackReply(String rawMessage, LiveParkingSnapshot s) {
        String q = rawMessage == null ? "" : rawMessage.toLowerCase();

        // Check for quick duration estimation (e.g. "how much for 3 hours")
        Matcher hoursMatcher = HOURS_PATTERN.matcher(q);
        if (hoursMatcher.find() && (q.contains("price") || q.contains("cost") || q.contains("rate")
                || q.contains("fee") || q.contains("charge") || q.contains("much") || q.contains("estimate"))) {
            int hrs = Math.max(1, Integer.parseInt(hoursMatcher.group(1)));
            int walkInTotal = hrs * s.currentHourlyRate;
            int advanceTotal = s.config.getReservationBaseFee() + walkInTotal;
            return String.format(
                    "For %d hour(s) today (%s at ₹%d/hr):\n" +
                    "• Walk-In: ₹%d (%d × ₹%d/hr)\n" +
                    "• Advance Reservation: ₹%d (₹%d reservation fee + %d × ₹%d/hr)",
                    hrs, s.isPeakToday ? "Weekend Peak" : "Weekday Rate", s.currentHourlyRate,
                    walkInTotal, hrs, s.currentHourlyRate,
                    advanceTotal, s.config.getReservationBaseFee(), hrs, s.currentHourlyRate);
        }

        if (q.contains("slot") || q.contains("available") || q.contains("free")
                || q.contains("empty") || q.contains("floor") || q.contains("occupied")) {
            return String.format(
                    "Live Slot Availability (%d/%d Free right now):\n" +
                    "• Occupied: %d | Reserved: %d\n" +
                    "• Floor 1 (%d/%d free) — Reservable: %s | Walk-In: %s\n" +
                    "• Floor 2 (%d/%d free) — Reservable: %s | Walk-In: %s\n" +
                    "Note: All %d slots are Four-Wheeler slots.",
                    s.availableCount, s.totalSlots,
                    s.occupiedCount, s.reservedCount,
                    s.floor1Available, s.floor1Total, s.floor1FreeReservable, s.floor1FreeWalkIn,
                    s.floor2Available, s.floor2Total, s.floor2FreeReservable, s.floor2FreeWalkIn,
                    s.totalSlots);
        }

        if (q.contains("rate") || q.contains("price") || q.contains("cost")
                || q.contains("fee") || q.contains("charge") || q.contains("weekend")) {
            return String.format(
                    "Current Parking Rates (Today: ₹%d/hr — %s):\n" +
                    "• Mon–Fri Standard: ₹%d/hour\n" +
                    "• Sat & Sun Peak: ₹%d/hour\n" +
                    "• Walk-In Parking: Hourly rate only (min 1 hr, %d-min exit grace before rounding up)\n" +
                    "• Advance Reservation: ₹%d base booking fee + hourly rate",
                    s.currentHourlyRate, s.isPeakToday ? "Weekend Peak" : "Weekday Standard",
                    s.config.getOffPeakHourlyRate(),
                    s.config.getPeakHourlyRate(),
                    s.config.getExitGraceMinutes(),
                    s.config.getReservationBaseFee());
        }

        if (q.contains("rule") || q.contains("buffer") || q.contains("grace")
                || q.contains("cancel") || q.contains("advance") || q.contains("walk") || q.contains("hour")) {
            return String.format(
                    "Advance Booking & Parking Rules:\n" +
                    "• Operating Hours: %02d:00 – %02d:00 (same-day 30-min intervals, min 1 hr).\n" +
                    "• Reservation Slots: 6 dedicated slots (A101–A103, B101–B103); remaining 14 slots are for Walk-Ins.\n" +
                    "• Buffer Policy: %d minutes blocked before & after each reservation.\n" +
                    "• Exit Grace: %d-minute grace at exit before rounding up to the next hour.\n" +
                    "• Cancellation: 100%% free refund if cancelled >= %d minutes before arrival; forfeited within %d minutes.",
                    s.config.getOpeningHour(), s.config.getClosingHour(),
                    s.config.getBufferMinutes(),
                    s.config.getExitGraceMinutes(),
                    s.config.getFreeCancelCutoffMinutes(), s.config.getFreeCancelCutoffMinutes());
        }

        return String.format(
                "Hello! Right now %d of %d Four-Wheeler slots are available (Today's rate: ₹%d/hr). " +
                "You can ask me about free slots by floor, parking rates, price estimates, or advance booking & cancellation rules!",
                s.availableCount, s.totalSlots, s.currentHourlyRate);
    }

    /** Immutable snapshot holder computed per request from live services. */
    private static class LiveParkingSnapshot {
        final List<SlotResponse> slots;
        final PricingConfig config;
        final boolean isPeakToday;
        final int currentHourlyRate;
        final int totalSlots;
        final long availableCount;
        final long reservedCount;
        final long occupiedCount;
        final long maintenanceCount;
        final long floor1Total;
        final long floor1Available;
        final String floor1FreeReservable;
        final String floor1FreeWalkIn;
        final long floor2Total;
        final long floor2Available;
        final String floor2FreeReservable;
        final String floor2FreeWalkIn;

        LiveParkingSnapshot(List<SlotResponse> slots, PricingConfig config, boolean isPeakToday, int currentHourlyRate) {
            this.slots = slots;
            this.config = config;
            this.isPeakToday = isPeakToday;
            this.currentHourlyRate = currentHourlyRate;
            this.totalSlots = slots.size();
            this.availableCount = slots.stream().filter(s -> s.getStatus() == SlotStatus.AVAILABLE).count();
            this.reservedCount = slots.stream().filter(s -> s.getStatus() == SlotStatus.RESERVED).count();
            this.occupiedCount = slots.stream().filter(s -> s.getStatus() == SlotStatus.OCCUPIED).count();
            this.maintenanceCount = slots.stream().filter(s -> s.getStatus() == SlotStatus.MAINTENANCE).count();

            this.floor1Total = slots.stream().filter(s -> s.getFloorNumber() == 1).count();
            this.floor1Available = slots.stream().filter(s -> s.getFloorNumber() == 1 && s.getStatus() == SlotStatus.AVAILABLE).count();
            this.floor1FreeReservable = joinFreeSlots(slots, 1, true);
            this.floor1FreeWalkIn = joinFreeSlots(slots, 1, false);

            this.floor2Total = slots.stream().filter(s -> s.getFloorNumber() == 2).count();
            this.floor2Available = slots.stream().filter(s -> s.getFloorNumber() == 2 && s.getStatus() == SlotStatus.AVAILABLE).count();
            this.floor2FreeReservable = joinFreeSlots(slots, 2, true);
            this.floor2FreeWalkIn = joinFreeSlots(slots, 2, false);
        }

        private static String joinFreeSlots(List<SlotResponse> slots, int floor, boolean reservable) {
            String joined = slots.stream()
                    .filter(s -> s.getFloorNumber() == floor
                            && s.isReservable() == reservable
                            && s.getStatus() == SlotStatus.AVAILABLE)
                    .map(SlotResponse::getSlotNumber)
                    .collect(Collectors.joining(", "));
            return joined.isBlank() ? "None" : joined;
        }
    }
}
