package com.smartparking.dto;

/**
 * Response payload returned by POST /api/chat containing the assistant's reply.
 */
public class ChatResponse {

    private String reply;

    public ChatResponse() {
    }

    public ChatResponse(String reply) {
        this.reply = reply;
    }

    public String getReply() {
        return reply;
    }

    public void setReply(String reply) {
        this.reply = reply;
    }
}
