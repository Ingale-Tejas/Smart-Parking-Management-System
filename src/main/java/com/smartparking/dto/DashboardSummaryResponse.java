package com.smartparking.dto;

/**
 * Live Admin Dashboard summary calculated directly from MySQL tables (never hardcoded).
 */
public class DashboardSummaryResponse {

    private long totalSlots;
    private long availableSlots;
    private long reservedSlots;
    private long occupiedSlots;
    private long maintenanceSlots;

    private long twoWheelerTotal;
    private long twoWheelerAvailable;
    private long fourWheelerTotal;
    private long fourWheelerAvailable;
    private long reservableFourWheelerTotal;

    private long activeReservedBookings;
    private long activeCheckedInVehicles;
    private int todayRevenue;
    private long todayCompletedOrSettledCount;

    // --- Getters and Setters ---

    public long getTotalSlots() {
        return totalSlots;
    }

    public void setTotalSlots(long totalSlots) {
        this.totalSlots = totalSlots;
    }

    public long getAvailableSlots() {
        return availableSlots;
    }

    public void setAvailableSlots(long availableSlots) {
        this.availableSlots = availableSlots;
    }

    public long getReservedSlots() {
        return reservedSlots;
    }

    public void setReservedSlots(long reservedSlots) {
        this.reservedSlots = reservedSlots;
    }

    public long getOccupiedSlots() {
        return occupiedSlots;
    }

    public void setOccupiedSlots(long occupiedSlots) {
        this.occupiedSlots = occupiedSlots;
    }

    public long getMaintenanceSlots() {
        return maintenanceSlots;
    }

    public void setMaintenanceSlots(long maintenanceSlots) {
        this.maintenanceSlots = maintenanceSlots;
    }

    public long getTwoWheelerTotal() {
        return twoWheelerTotal;
    }

    public void setTwoWheelerTotal(long twoWheelerTotal) {
        this.twoWheelerTotal = twoWheelerTotal;
    }

    public long getTwoWheelerAvailable() {
        return twoWheelerAvailable;
    }

    public void setTwoWheelerAvailable(long twoWheelerAvailable) {
        this.twoWheelerAvailable = twoWheelerAvailable;
    }

    public long getFourWheelerTotal() {
        return fourWheelerTotal;
    }

    public void setFourWheelerTotal(long fourWheelerTotal) {
        this.fourWheelerTotal = fourWheelerTotal;
    }

    public long getFourWheelerAvailable() {
        return fourWheelerAvailable;
    }

    public void setFourWheelerAvailable(long fourWheelerAvailable) {
        this.fourWheelerAvailable = fourWheelerAvailable;
    }

    public long getReservableFourWheelerTotal() {
        return reservableFourWheelerTotal;
    }

    public void setReservableFourWheelerTotal(long reservableFourWheelerTotal) {
        this.reservableFourWheelerTotal = reservableFourWheelerTotal;
    }

    public long getActiveReservedBookings() {
        return activeReservedBookings;
    }

    public void setActiveReservedBookings(long activeReservedBookings) {
        this.activeReservedBookings = activeReservedBookings;
    }

    public long getActiveCheckedInVehicles() {
        return activeCheckedInVehicles;
    }

    public void setActiveCheckedInVehicles(long activeCheckedInVehicles) {
        this.activeCheckedInVehicles = activeCheckedInVehicles;
    }

    public int getTodayRevenue() {
        return todayRevenue;
    }

    public void setTodayRevenue(int todayRevenue) {
        this.todayRevenue = todayRevenue;
    }

    public long getTodayCompletedOrSettledCount() {
        return todayCompletedOrSettledCount;
    }

    public void setTodayCompletedOrSettledCount(long todayCompletedOrSettledCount) {
        this.todayCompletedOrSettledCount = todayCompletedOrSettledCount;
    }
}
