package com.smartparking.dto;

import com.smartparking.entity.enums.BookingStatus;
import com.smartparking.entity.enums.BookingType;
import com.smartparking.entity.enums.VehicleCategory;

import java.time.LocalDateTime;

/**
 * Read-only preview returned on the Admin 'Vehicle Exit Gate' screen when searching
 * for a parked vehicle before clicking 'Confirm and Exit'.
 */
public class ExitPreviewResponse {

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
    private LocalDateTime arrivalTime;
    private LocalDateTime previewExitTime;
    private long parkedMinutes;
    private int billableHours;
    private int hourlyRate;
    private int reservationFee;
    private int totalFare;
    private String fareBreakdown;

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

    public LocalDateTime getArrivalTime() {
        return arrivalTime;
    }

    public void setArrivalTime(LocalDateTime arrivalTime) {
        this.arrivalTime = arrivalTime;
    }

    public LocalDateTime getPreviewExitTime() {
        return previewExitTime;
    }

    public void setPreviewExitTime(LocalDateTime previewExitTime) {
        this.previewExitTime = previewExitTime;
    }

    public long getParkedMinutes() {
        return parkedMinutes;
    }

    public void setParkedMinutes(long parkedMinutes) {
        this.parkedMinutes = parkedMinutes;
    }

    public int getBillableHours() {
        return billableHours;
    }

    public void setBillableHours(int billableHours) {
        this.billableHours = billableHours;
    }

    public int getHourlyRate() {
        return hourlyRate;
    }

    public void setHourlyRate(int hourlyRate) {
        this.hourlyRate = hourlyRate;
    }

    public int getReservationFee() {
        return reservationFee;
    }

    public void setReservationFee(int reservationFee) {
        this.reservationFee = reservationFee;
    }

    public int getTotalFare() {
        return totalFare;
    }

    public void setTotalFare(int totalFare) {
        this.totalFare = totalFare;
    }

    public String getFareBreakdown() {
        return fareBreakdown;
    }

    public void setFareBreakdown(String fareBreakdown) {
        this.fareBreakdown = fareBreakdown;
    }
}
