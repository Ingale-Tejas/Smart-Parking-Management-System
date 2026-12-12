package com.smartparking.exception;

/** Thrown when user input violates business constraints like operating hours (HTTP 400). */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
