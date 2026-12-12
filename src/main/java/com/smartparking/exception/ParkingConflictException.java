package com.smartparking.exception;

/**
 * Thrown when a booking or slot assignment violates availability or concurrency rules
 * such as double booking, full parking, or invalid state transitions (HTTP 409).
 */
public class ParkingConflictException extends RuntimeException {
    public ParkingConflictException(String message) {
        super(message);
    }
}
