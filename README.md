# Smart Parking Management & Reservation System

A full-stack **Smart Parking Management & Reservation System** upgraded from Core Java + JDBC into **Spring Boot, Spring Data JPA, MySQL, REST APIs, HTML5, CSS3, and Vanilla JavaScript**.

*(The original console-based Java application is preserved on the `legacy-console` git branch.)*

---

## Implemented Features

1. **20-Slot 2-Floor Four-Wheeler Layout (Stored in MySQL `parking_slots`)**
   - **Floor 1 (`A101`–`A103`)** & **Floor 2 (`B101`–`B103`)**: 6 dedicated Four-Wheeler Advance Reservation slots (shown as clickable Green/Red blocks).
   - **Floor 1 (`A104`–`A110`)** & **Floor 2 (`B104`–`B110`)**: 14 Four-Wheeler Walk-In slots (nearest slot auto-allocated; protected from advance reservations).
2. **Same-Day Advance Reservations & Walk-Ins (`08:00 AM – 10:00 PM`)**
   - Clean **30-minute interval dropdown** (`Now`, `08:00`, `08:30`, `09:00`...) with minimum 1-hour duration.
   - **30-Minute Buffer Window** automatically blocked before and after every advance reservation.
   - Unique Booking / Ticket IDs (`WLK-...` and `RES-...`) with Digital Ticket view.
3. **Double-Booking Prevention**
   - `@Transactional` + MySQL Pessimistic Write Locks (`SELECT ... FOR UPDATE`) serialize simultaneous booking attempts on the same slot.
4. **Dynamic Pricing Engine (`pricing_config` in MySQL)**
   - **Mon–Fri**: ₹10/hr | **Sat & Sun**: ₹20/hr (all day).
   - **Advance Reservation**: ₹50 base fee + hourly rate.
   - Live pre-booking cost estimator + 1-hour free cancellation refund policy.
5. **Admin Dashboard & Notepad `.txt` Report**
   - Live MySQL counts, slot maintenance controls, dynamic rule configuration, gate actions, and daily revenue export to `reports/todays_report.txt` (with browser download).

---

## How to Run

1. Make sure **MySQL 8** is running with database `smart_parking_system` (connection settings in `src/main/resources/application.properties`).
2. Start the Spring Boot app from IntelliJ (`SmartParkingApplication.java`) or via Maven:
   ```powershell
   $env:JAVA_HOME = "C:\Program Files\Java\jdk-23"
   & "C:\Program Files\JetBrains\IntelliJ IDEA 2026.1\plugins\maven\lib\maven3\bin\mvn.cmd" spring-boot:run
   ```
3. Open **http://localhost:8080** in your browser.
4. See [docs/ARCHITECTURE_AND_API.md](docs/ARCHITECTURE_AND_API.md) for full database schema & REST API reference.
