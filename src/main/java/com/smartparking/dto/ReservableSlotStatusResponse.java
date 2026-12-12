package com.smartparking.dto;

/**
 * Represents one of the 6 reservable slots (A101-A103, B101-B103) for a requested
 * arrival time & duration window, so the UI can render Green (available) vs Red (booked) blocks.
 */
public class ReservableSlotStatusResponse {

    private String slotNumber;
    private Integer floorNumber;
    private boolean available;
    private String statusLabel;
    private String conflictInfo;

    public ReservableSlotStatusResponse(String slotNumber, Integer floorNumber,
                                        boolean available, String statusLabel, String conflictInfo) {
        this.slotNumber = slotNumber;
        this.floorNumber = floorNumber;
        this.available = available;
        this.statusLabel = statusLabel;
        this.conflictInfo = conflictInfo;
    }

    public String getSlotNumber() {
        return slotNumber;
    }

    public Integer getFloorNumber() {
        return floorNumber;
    }

    public boolean isAvailable() {
        return available;
    }

    public String getStatusLabel() {
        return statusLabel;
    }

    public String getConflictInfo() {
        return conflictInfo;
    }
}
