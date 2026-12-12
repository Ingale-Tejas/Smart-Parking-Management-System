package com.smartparking.entity.enums;

/**
 * Lifecycle states of a parking booking / ticket:
 * - RESERVED: Advance booking confirmed; waiting for customer arrival / gate check-in.
 * - CHECKED_IN: Customer has arrived and checked in (walk-in starts directly in CHECKED_IN).
 * - COMPLETED: Vehicle has exited and final bill is settled.
 * - CANCELLED: Reservation cancelled by customer or admin before check-in.
 */
public enum BookingStatus {
    RESERVED,
    CHECKED_IN,
    COMPLETED,
    CANCELLED
}
