package com.smartparking.entity.enums;

/**
 * Operational status of a parking slot.
 * - AVAILABLE: Ready for parking / booking.
 * - RESERVED: Currently held in an active reservation or 30-min arrival buffer window.
 * - OCCUPIED: A vehicle is currently physically parked here.
 * - MAINTENANCE: Disabled by Admin (cannot be booked or assigned to walk-ins).
 */
public enum SlotStatus {
    AVAILABLE,
    RESERVED,
    OCCUPIED,
    MAINTENANCE
}
