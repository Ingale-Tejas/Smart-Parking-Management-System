package com.smartparking.dto;

import com.smartparking.entity.enums.SlotStatus;
import com.smartparking.entity.enums.VehicleCategory;

import java.util.List;

/**
 * Response DTO representing a parking slot along with its live computed status
 * and today's reserved time windows (including 30-min buffers).
 */
public class SlotResponse {

    private Long id;
    private String slotNumber;
    private Integer floorNumber;
    private VehicleCategory vehicleCategory;
    private boolean reservable;
    private SlotStatus status;
    private String currentVehicleNumber;
    private String currentBookingCode;
    private List<BookedWindow> todayBookedWindows;

    public static class BookedWindow {
        private String bookingCode;
        private String scheduledRange;
        private String blockedRangeWithBuffer;
        private String bookingStatus;

        public BookedWindow(String bookingCode, String scheduledRange, String blockedRangeWithBuffer, String bookingStatus) {
            this.bookingCode = bookingCode;
            this.scheduledRange = scheduledRange;
            this.blockedRangeWithBuffer = blockedRangeWithBuffer;
            this.bookingStatus = bookingStatus;
        }

        public String getBookingCode() {
            return bookingCode;
        }

        public String getScheduledRange() {
            return scheduledRange;
        }

        public String getBlockedRangeWithBuffer() {
            return blockedRangeWithBuffer;
        }

        public String getBookingStatus() {
            return bookingStatus;
        }
    }

    // --- Getters and Setters ---

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public VehicleCategory getVehicleCategory() {
        return vehicleCategory;
    }

    public void setVehicleCategory(VehicleCategory vehicleCategory) {
        this.vehicleCategory = vehicleCategory;
    }

    public boolean isReservable() {
        return reservable;
    }

    public void setReservable(boolean reservable) {
        this.reservable = reservable;
    }

    public SlotStatus getStatus() {
        return status;
    }

    public void setStatus(SlotStatus status) {
        this.status = status;
    }

    public String getCurrentVehicleNumber() {
        return currentVehicleNumber;
    }

    public void setCurrentVehicleNumber(String currentVehicleNumber) {
        this.currentVehicleNumber = currentVehicleNumber;
    }

    public String getCurrentBookingCode() {
        return currentBookingCode;
    }

    public void setCurrentBookingCode(String currentBookingCode) {
        this.currentBookingCode = currentBookingCode;
    }

    public List<BookedWindow> getTodayBookedWindows() {
        return todayBookedWindows;
    }

    public void setTodayBookedWindows(List<BookedWindow> todayBookedWindows) {
        this.todayBookedWindows = todayBookedWindows;
    }
}
