package com.smartparking.entity;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Upgraded mapping of your existing 'parking_history' MySQL table.
 * Preserves all original columns (ticket_id, owner_name, vehicle_type, vehicle_number,
 * entry_time, exit_time, parking_duration, total_fee) while adding slot, booking type,
 * final status, refund amount, and record_date so daily reports filter accurately by day!
 */
@Entity
@Table(name = "parking_history", indexes = {
        @Index(name = "idx_history_record_date", columnList = "record_date")
})
public class ParkingHistory {

    @Id
    @Column(name = "ticket_id", length = 20)
    private String ticketId;

    @Column(name = "owner_name", length = 100)
    private String ownerName;

    @Column(name = "vehicle_type", length = 20)
    private String vehicleType;

    @Column(name = "vehicle_number", length = 20)
    private String vehicleNumber;

    @Column(name = "entry_time")
    private LocalDateTime entryTime;

    @Column(name = "exit_time")
    private LocalDateTime exitTime;

    @Column(name = "parking_duration", length = 50)
    private String parkingDuration;

    @Column(name = "total_fee")
    private Integer totalFee;

    // --- New columns added safely alongside existing schema ---

    @Column(name = "slot_number", length = 10)
    private String slotNumber;

    @Column(name = "booking_type", length = 20)
    private String bookingType;

    @Column(name = "status", length = 25)
    private String status;

    @Column(name = "refund_amount")
    private Integer refundAmount = 0;

    /** Date used to calculate End-of-Day revenue & generate todays_report.txt */
    @Column(name = "record_date")
    private LocalDate recordDate;

    public ParkingHistory() {
    }

    // --- Getters and Setters ---

    public String getTicketId() {
        return ticketId;
    }

    public void setTicketId(String ticketId) {
        this.ticketId = ticketId;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    public String getVehicleType() {
        return vehicleType;
    }

    public void setVehicleType(String vehicleType) {
        this.vehicleType = vehicleType;
    }

    public String getVehicleNumber() {
        return vehicleNumber;
    }

    public void setVehicleNumber(String vehicleNumber) {
        this.vehicleNumber = vehicleNumber;
    }

    public LocalDateTime getEntryTime() {
        return entryTime;
    }

    public void setEntryTime(LocalDateTime entryTime) {
        this.entryTime = entryTime;
    }

    public LocalDateTime getExitTime() {
        return exitTime;
    }

    public void setExitTime(LocalDateTime exitTime) {
        this.exitTime = exitTime;
    }

    public String getParkingDuration() {
        return parkingDuration;
    }

    public void setParkingDuration(String parkingDuration) {
        this.parkingDuration = parkingDuration;
    }

    public Integer getTotalFee() {
        return totalFee;
    }

    public void setTotalFee(Integer totalFee) {
        this.totalFee = totalFee;
    }

    public String getSlotNumber() {
        return slotNumber;
    }

    public void setSlotNumber(String slotNumber) {
        this.slotNumber = slotNumber;
    }

    public String getBookingType() {
        return bookingType;
    }

    public void setBookingType(String bookingType) {
        this.bookingType = bookingType;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getRefundAmount() {
        return refundAmount;
    }

    public void setRefundAmount(Integer refundAmount) {
        this.refundAmount = refundAmount;
    }

    public LocalDate getRecordDate() {
        return recordDate;
    }

    public void setRecordDate(LocalDate recordDate) {
        this.recordDate = recordDate;
    }
}
