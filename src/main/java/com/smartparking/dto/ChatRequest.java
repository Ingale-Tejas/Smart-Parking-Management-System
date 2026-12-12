package com.smartparking.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload sent by the floating Parking Assistant chat widget to POST /api/chat.
 */
public class ChatRequest {

    @NotBlank(message = "Message cannot be empty")
    private String message;

    public ChatRequest() {
    }

    public ChatRequest(String message) {
        this.message = message;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
