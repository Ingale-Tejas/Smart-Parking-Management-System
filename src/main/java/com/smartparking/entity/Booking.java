package com.smartparking.entity;

import com.smartparking.entity.enums.BookingStatus;
import com.smartparking.entity.enums.BookingType;
import com.smartparking.entity.enums.VehicleCategory;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Represents both Walk-In parking tickets and Advance Reservations in MySQL ('bookings' table).
 *
 * Key Interview Concept - 30-Minute Buffer Window:
 *   Suppose a customer books B201 from 17:00 to 19:00 (5 PM - 7 PM).
 *   We store:
 *     - scheduledStart  = 17:00
 *     - scheduledEnd    = 19:00
 *     - effectiveStart  = 16:30 (scheduledStart - 30 min buffer)
 *     - effectiveEnd    = 19:30 (scheduledEnd   + 30 min buffer)
 *   Any new booking requesting [newStart, newEnd] is blocked if it overlaps
 *   [effectiveStart, effectiveEnd], protecting a 30-min turnaround before and after!
 */
@Entity
@Table(name = "bookings", indexes = {
        @Index(name = "idx_booking_slot_window", columnList = "slot_id, status, effective_start, effective_end"),
        @Index(name = "idx_booking_code", columnList = "booking_code"),
        @Index(name = "idx_booking_vehicle", columnList = "vehicle_number")
})
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Unique human-readable Ticket / Booking ID (<= 20 chars so it matches parking_history.ticket_id) */
    @Column(name = "booking_code", nullable = false, unique = true, length = 20)
    private String bookingCode;

    /** Many bookings over time can reference one ParkingSlot */
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "slot_id", nullable = false)
    private ParkingSlot slot;

    @Column(name = "owner_name", nullable = false, length = 100)
    private String ownerName;

    @Column(name = "owner_mobile", nullable = false, length = 15)
    private String ownerMobile;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_category", nullable = false, length = 20)
    private VehicleCategory vehicleCategory;

    @Column(name = "vehicle_model", nullable = false, length = 50)
    private String vehicleModel;

    @Column(name = "vehicle_number", nullable = false, length = 20)
    private String vehicleNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "booking_type", nullable = false, length = 20)
    private BookingType bookingType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 25)
    private BookingStatus status;

    /** Customer's requested arrival time (for walk-in, equals actualEntryTime) */
    @Column(name = "scheduled_start", nullable = false)
    private LocalDateTime scheduledStart;

    /** Customer's requested departure time (for walk-in, nullable until exit) */
    @Column(name = "scheduled_end")
    private LocalDateTime scheduledEnd;

    /** scheduledStart minus 30-min buffer (used for overlap detection) */
    @Column(name = "effective_start", nullable = false)
    private LocalDateTime effectiveStart;

    /** scheduledEnd plus 30-min buffer (used for overlap detection) */
    @Column(name = "effective_end")
    private LocalDateTime effectiveEnd;

    /** Exact timestamp when vehicle actually entered / checked in */
    @Column(name = "actual_entry_time")
    private LocalDateTime actualEntryTime;

    /** Exact timestamp when vehicle exited, cancelled, or expired */
    @Column(name = "actual_exit_time")
    private LocalDateTime actualExitTime;

    /** Number of hours initially booked for advance reservations */
    @Column(name = "booked_hours")
    private Integer bookedHours;

    /** Hourly rate applied at booking/entry time (₹10 Mon-Fri, ₹20 Sat-Sun) */
    @Column(name = "hourly_rate", nullable = false)
    private Integer hourlyRate;

    /** ₹50 for ADVANCE reservations, ₹0 for WALK_IN */
    @Column(name = "reservation_fee", nullable = false)
    private Integer reservationFee = 0;

    /** Upfront estimated charge before booking (for walk-in, shows 1st-hour base rate) */
    @Column(name = "estimated_amount", nullable = false)
    private Integer estimatedAmount = 0;

    /** Final settled charge after exit, cancellation, or no-show forfeiture */
    @Column(name = "final_amount", nullable = false)
    private Integer finalAmount = 0;

    /** Amount refunded if cancelled at least 1 hour before scheduledStart */
    @Column(name = "refund_amount", nullable = false)
    private Integer refundAmount = 0;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public Booking() {
    }

    @PrePersist
    public void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }

    // --- Getters and Setters ---

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getBookingCode() {
        return bookingCode;
    }

    public void setBookingCode(String bookingCode) {
        this.bookingCode = bookingCode;
    }

    public ParkingSlot getSlot() {
        return slot;
    }

    public void setSlot(ParkingSlot slot) {
        this.slot = slot;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    public String getOwnerMobile() {
        return ownerMobile;
    }

    public void setOwnerMobile(String ownerMobile) {
        this.ownerMobile = ownerMobile;
    }

    public VehicleCategory getVehicleCategory() {
        return vehicleCategory;
    }

    public void setVehicleCategory(VehicleCategory vehicleCategory) {
        this.vehicleCategory = vehicleCategory;
    }

    public String getVehicleModel() {
        return vehicleModel;
    }

    public void setVehicleModel(String vehicleModel) {
        this.vehicleModel = vehicleModel;
    }

    public String getVehicleNumber() {
        return vehicleNumber;
    }

    public void setVehicleNumber(String vehicleNumber) {
        this.vehicleNumber = vehicleNumber;
    }

    public BookingType getBookingType() {
        return bookingType;
    }

    public void setBookingType(BookingType bookingType) {
        this.bookingType = bookingType;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public void setStatus(BookingStatus status) {
        this.status = status;
    }

    public LocalDateTime getScheduledStart() {
        return scheduledStart;
    }

    public void setScheduledStart(LocalDateTime scheduledStart) {
        this.scheduledStart = scheduledStart;
    }

    public LocalDateTime getScheduledEnd() {
        return scheduledEnd;
    }

    public void setScheduledEnd(LocalDateTime scheduledEnd) {
        this.scheduledEnd = scheduledEnd;
    }

    public LocalDateTime getEffectiveStart() {
        return effectiveStart;
    }

    public void setEffectiveStart(LocalDateTime effectiveStart) {
        this.effectiveStart = effectiveStart;
    }

    public LocalDateTime getEffectiveEnd() {
        return effectiveEnd;
    }

    public void setEffectiveEnd(LocalDateTime effectiveEnd) {
        this.effectiveEnd = effectiveEnd;
    }

    public LocalDateTime getActualEntryTime() {
        return actualEntryTime;
    }

    public void setActualEntryTime(LocalDateTime actualEntryTime) {
        this.actualEntryTime = actualEntryTime;
    }

    public LocalDateTime getActualExitTime() {
        return actualExitTime;
    }

    public void setActualExitTime(LocalDateTime actualExitTime) {
        this.actualExitTime = actualExitTime;
    }

    public Integer getBookedHours() {
        return bookedHours;
    }

    public void setBookedHours(Integer bookedHours) {
        this.bookedHours = bookedHours;
    }

    public Integer getHourlyRate() {
        return hourlyRate;
    }

    public void setHourlyRate(Integer hourlyRate) {
        this.hourlyRate = hourlyRate;
    }

    public Integer getReservationFee() {
        return reservationFee;
    }

    public void setReservationFee(Integer reservationFee) {
        this.reservationFee = reservationFee;
    }

    public Integer getEstimatedAmount() {
        return estimatedAmount;
    }

    public void setEstimatedAmount(Integer estimatedAmount) {
        this.estimatedAmount = estimatedAmount;
    }

    public Integer getFinalAmount() {
        return finalAmount;
    }

    public void setFinalAmount(Integer finalAmount) {
        this.finalAmount = finalAmount;
    }

    public Integer getRefundAmount() {
        return refundAmount;
    }

    public void setRefundAmount(Integer refundAmount) {
        this.refundAmount = refundAmount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
