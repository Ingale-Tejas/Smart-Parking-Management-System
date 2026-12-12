package com.smartparking.controller;

import com.smartparking.dto.ChatRequest;
import com.smartparking.dto.ChatResponse;
import com.smartparking.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Isolated REST controller for the AI Parking Assistant Chatbot.
 * Delegates all logic to ChatService without touching any existing parking endpoints.
 */
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping
    public ResponseEntity<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        String reply = chatService.askAssistant(request.getMessage());
        return ResponseEntity.ok(new ChatResponse(reply));
    }
}
