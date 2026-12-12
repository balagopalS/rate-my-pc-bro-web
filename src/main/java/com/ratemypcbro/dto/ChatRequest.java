package com.ratemypcbro.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for multi-turn hardware/software chat follow-ups.
 * Omit or pass null/blank {@code sessionId} to start a new conversation.
 */
public record ChatRequest(
        String sessionId,
        @NotBlank(message = "message must not be blank") String message
) {}
