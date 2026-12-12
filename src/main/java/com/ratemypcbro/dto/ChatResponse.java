package com.ratemypcbro.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * Response payload for multi-turn chat, returning the active {@code sessionId} for follow-up turns.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ChatResponse(
        String sessionId,
        String reply,
        List<ToolCallTrace> toolCallTrace
) {}
