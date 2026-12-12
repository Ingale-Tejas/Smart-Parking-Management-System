package com.smartparking.dto;

import jakarta.validation.constraints.*;

/**
 * Request payload for creating a same-day Advance Reservation (Four-Wheeler only).
 * Arrival time is sent as HH:mm (e.g. "17:00") for today's date within operating hours (08:00 - 22:00).
 * Slot selection is optional: if slotNumber is blank/null, the system picks the first free reservable slot.
 */
public class AdvanceBookingRequest {

    @NotBlank(message = "Owner name is required")
    private String ownerName;

    @NotBlank(message = "Mobile number is required")
    @Pattern(regexp = "^[0-9]{10}$", message = "Mobile number must be 10 digits")
    private String ownerMobile;

    @NotBlank(message = "Vehicle model is required")
    private String vehicleModel;

    @NotBlank(message = "Vehicle number is required")
    private String vehicleNumber;

    /** Optional: choose one of the 5 reservable slots (e.g. B201..B205), or leave blank for auto-pick */
    private String slotNumber;

    /** Today's arrival time in HH:mm format, e.g. "17:00" */
    @NotBlank(message = "Arrival time (HH:mm) is required")
    @Pattern(regexp = "^([01]?[0-9]|2[0-3]):[0-5][0-9]$", message = "Arrival time must be in HH:mm format")
    private String arrivalTime;

    @NotNull(message = "Duration hours is required")
    @Min(value = 1, message = "Minimum booking duration is 1 hour")
    @Max(value = 14, message = "Duration cannot exceed mall operating hours (14 hours)")
    private Integer durationHours;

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

    public String getSlotNumber() {
        return slotNumber;
    }

    public void setSlotNumber(String slotNumber) {
        this.slotNumber = slotNumber;
    }

    public String getArrivalTime() {
        return arrivalTime;
    }

    public void setArrivalTime(String arrivalTime) {
        this.arrivalTime = arrivalTime;
    }

    public Integer getDurationHours() {
        return durationHours;
    }

    public void setDurationHours(Integer durationHours) {
        this.durationHours = durationHours;
    }
}
