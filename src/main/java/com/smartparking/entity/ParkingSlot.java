package com.smartparking.entity;

import com.smartparking.entity.enums.SlotStatus;
import com.smartparking.entity.enums.VehicleCategory;
import jakarta.persistence.*;

/**
 * Represents a physical Four-Wheeler parking slot stored in the 'parking_slots' MySQL table.
 * Replaces the old hardcoded ArrayList in slotManager.java.
 *
 * Default layout (20 Total Slots across 2 Floors):
 *   - Floor 1: A101 to A103 (3 Advance Reservation slots, reservable = true)
 *   - Floor 1: A104 to A110 (7 Walk-In slots)
 *   - Floor 2: B101 to B103 (3 Advance Reservation slots, reservable = true)
 *   - Floor 2: B104 to B110 (7 Walk-In slots)
 */
@Entity
@Table(name = "parking_slots")
public class ParkingSlot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Unique slot code such as A101, B201, C305 */
    @Column(name = "slot_number", nullable = false, unique = true, length = 10)
    private String slotNumber;

    /** Mall parking floor: 1 = Two-Wheeler, 2 & 3 = Four-Wheeler */
    @Column(name = "floor_number", nullable = false)
    private Integer floorNumber;

    /** TWO_WHEELER or FOUR_WHEELER */
    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_category", nullable = false, length = 20)
    private VehicleCategory vehicleCategory;

    /**
     * true  = Dedicated to Advance Reservations (B201-B205). Walk-ins will NOT take these.
     * false = Dedicated to Walk-in vehicles so advance bookings never starve walk-in space.
     */
    @Column(name = "reservable", nullable = false)
    private boolean reservable = false;

    /**
     * Persistent slot status (AVAILABLE, OCCUPIED, MAINTENANCE).
     * Note: RESERVED status for future time windows is tracked via the 'bookings' table
     * so multiple non-overlapping bookings can exist on the same day.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SlotStatus status = SlotStatus.AVAILABLE;

    public ParkingSlot() {
    }

    public ParkingSlot(String slotNumber, Integer floorNumber, VehicleCategory vehicleCategory, boolean reservable, SlotStatus status) {
        this.slotNumber = slotNumber;
        this.floorNumber = floorNumber;
        this.vehicleCategory = vehicleCategory;
        this.reservable = reservable;
        this.status = status;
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
}
