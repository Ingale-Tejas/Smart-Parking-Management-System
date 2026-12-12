# Smart Parking Management System — Architecture, Database & API Guide

This document explains how your upgraded **Spring Boot + Spring Data JPA + MySQL + Web UI** project works, so you can easily read the code, modify settings, and explain every component in interviews.

---

## 1. Layered Architecture (Separation of Concerns)

```text
Browser (HTML5 / CSS3 / Vanilla JS)
        |
        v  (REST JSON over HTTP)
controller/    -> Thin endpoints only (@Valid input + HTTP status)
        |
        v
service/       -> All business rules (@Transactional, locking, pricing, scheduler, reports)
        |
        v
repository/    -> Spring Data JPA + Pessimistic Write Locks (SELECT ... FOR UPDATE)
        |
        v
entity/        -> JPA entities mapped to MySQL tables
```

---

## 2. Database Schema (`smart_parking_system` in MySQL)

1. **`parking_slots`** (20 seeded Four-Wheeler slots on first run by `DataInitializer`)
   - **Floor 1 (`A101`–`A103`)**: 3 Advance Reservation slots (`reservable = true`).
   - **Floor 1 (`A104`–`A110`)**: 7 Walk-In slots (`reservable = false`).
   - **Floor 2 (`B101`–`B103`)**: 3 Advance Reservation slots (`reservable = true`).
   - **Floor 2 (`B104`–`B110`)**: 7 Walk-In slots (`reservable = false`).
   - Statuses: `AVAILABLE`, `RESERVED`, `OCCUPIED`, `MAINTENANCE`.

2. **`bookings`**
   - Stores both `WALK_IN` and `ADVANCE` bookings with unique `booking_code` (`WLK-...` or `RES-...`).
   - Stores `scheduled_start`, `scheduled_end`, plus **`effective_start` (`-30 min`)** and **`effective_end` (`+30 min`)** for buffer-aware overlap detection.
   - Lifecycle statuses: `RESERVED` -> `CHECKED_IN` -> `COMPLETED` (or `CANCELLED`).

3. **`pricing_config`** (All rules stored in MySQL, editable via Admin Dashboard)
   - `off_peak_hourly_rate`: `10` (Mon–Fri ₹10/hr)
   - `peak_hourly_rate`: `20` (Sat & Sun ₹20/hr)
   - `reservation_base_fee`: `50` (₹50 base fee for Advance Reservations)
   - `buffer_minutes`: `30` (30-min before & after each reservation)
   - `free_cancel_cutoff_minutes`: `60` (Free cancellation >= 1 hour before arrival)
   - `opening_hour`: `8` (`08:00 AM`) | `closing_hour`: `22` (`10:00 PM`)
   - `exit_grace_minutes`: `5` (e.g., 1 hr 04 min = 1 hr; 1 hr 20 min = 2 hrs)

4. **`parking_history`** (Preserves & extends original `parking_history` table)
   - Stores settled `COMPLETED` and `CANCELLED` records with `record_date` so daily revenue and `reports/todays_report.txt` filter accurately by date.

*(Your original console project code is preserved safely on the `legacy-console` git branch.)*

---

## 3. REST API Endpoints

### Slots (`/api/slots`)
- `GET /api/slots` — Live status of all 20 slots + today's booked windows.
- `GET /api/slots/reservable/available?arrivalTime=17:00&durationHours=2` — Free slots among `A101–A103` & `B101–B103` for that time window.
- `GET /api/slots/reservable/status?arrivalTime=17:00&durationHours=2` — All 6 reservable slots with `available` (Green) vs `BOOKED`/`MAINTENANCE` (Red) status for block-wise UI rendering.

### Bookings (`/api/bookings`)
- `POST /api/bookings/walk-in` — Auto-assigns nearest available walk-in slot (`A101+` or `B206+`/`C301+`).
- `POST /api/bookings/advance` — Books one of `B201–B205` (or auto-picks) with 30-min buffer & pessimistic lock.
- `POST /api/bookings/{bookingCode}/check-in` — Marks `CHECKED_IN` (protects from No-Show expiry).
- `POST /api/bookings/{codeOrVehicle}/exit` — Calculates final fee, frees slot, saves `parking_history`.
- `POST /api/bookings/{bookingCode}/cancel` — Cancels reservation (100% refund if >= 60 min before arrival, else forfeited).
- `GET /api/bookings/search?query=...` — Finds an active (`RESERVED` or `CHECKED_IN`) vehicle by Vehicle Number or Ticket ID (for Admin Vehicle Search).
- `GET /api/bookings/exit-preview?query=...` — Read-only fare & duration preview for the Admin Vehicle Exit Gate screen before confirming exit.
- `GET /api/bookings/{bookingCode}` — Lookup single booking/ticket.
- `GET /api/bookings?status=ALL` — List bookings (optional status filter).

### Pricing (`/api/pricing`)
- `GET /api/pricing/rules` — Fetch active rules from MySQL.
- `GET /api/pricing/estimate?bookingType=ADVANCE&arrivalTime=17:00&durationHours=2` — Transparent pre-booking estimate.

### Admin (`/api/admin`)
- `GET /api/admin/dashboard` — Live slot counts + today's revenue from MySQL.
- `PATCH /api/admin/slots/{slotNumber}/status?status=MAINTENANCE` — Toggle slot `AVAILABLE` / `MAINTENANCE`.
- `POST /api/admin/slots` — Add a new slot dynamically.
- `PUT /api/admin/pricing` — Update dynamic pricing & rule values in MySQL.
- `GET /api/admin/reports/daily?date=YYYY-MM-DD` — Generate & save `reports/todays_report.txt`.
- `GET /api/admin/reports/daily/download?date=YYYY-MM-DD` — Download Notepad `.txt` report.
- `GET /api/admin/history` — View settled `parking_history` rows.
