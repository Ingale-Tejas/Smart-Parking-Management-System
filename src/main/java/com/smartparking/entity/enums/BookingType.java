package com.smartparking.entity.enums;

/**
 * Distinguishes how the customer entered the parking system:
 * - WALK_IN: Arrived directly at the mall gate; system auto-assigns nearest free slot; pays hourly fee at exit.
 * - ADVANCE: Reserved online in advance for a same-day time slot; pays ₹50 reservation fee + hourly rate.
 */
public enum BookingType {
    WALK_IN,
    ADVANCE
}
