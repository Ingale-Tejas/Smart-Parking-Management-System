package com.smartparking.exception;

/** Thrown when a requested slot, booking, or ticket is not found (HTTP 404). */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
