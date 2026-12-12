package com.smartparking.dto;

import com.smartparking.entity.enums.BookingStatus;
import com.smartparking.entity.enums.BookingType;
import com.smartparking.entity.enums.VehicleCategory;

import java.time.LocalDateTime;

/** Response DTO returned for all Booking, Ticket, Check-In, Exit, and Cancel endpoints. */
public class BookingResponse {

    private Long id;
    private String bookingCode;
    private String slotNumber;
    private Integer floorNumber;
    private String ownerName;
    private String ownerMobile;
    private VehicleCategory vehicleCategory;
    private String vehicleModel;
    private String vehicleNumber;
    private BookingType bookingType;
    private BookingStatus status;
    private LocalDateTime scheduledStart;
    private LocalDateTime scheduledEnd;
    private LocalDateTime effectiveStart;
    private LocalDateTime effectiveEnd;
    private LocalDateTime actualEntryTime;
    private LocalDateTime actualExitTime;
    private Integer bookedHours;
    private Integer hourlyRate;
    private Integer reservationFee;
    private Integer estimatedAmount;
    private Integer finalAmount;
    private Integer refundAmount;
    private boolean freeCancellationAvailable;
    private String message;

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

    public String getSlotNumber() {
        return slotNumber;
    }

    public void setSlotNumber(String slotNumber) {
        this.slotNumber = slotNumber;
    }

    public Integer getFloorNumber() {
        return floorNumber;
    }

    public void setFloorNumber(Integer floorNumber) {
        this.floorNumber = floorNumber;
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

    public boolean isFreeCancellationAvailable() {
        return freeCancellationAvailable;
    }

    public void setFreeCancellationAvailable(boolean freeCancellationAvailable) {
        this.freeCancellationAvailable = freeCancellationAvailable;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
