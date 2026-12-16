package com.ratemypcbro.dto;

import com.ratemypcbro.service.AiProvider;

import java.util.List;

/**
 * Safe setup status snapshot returned to the UI without exposing raw API keys.
 */
public record SetupStatusResponse(
        boolean setupCompleted,
        AiProvider.Type activeProvider,
        boolean openRouterConfigured,
        boolean tavilyConfigured,
        boolean ollamaReachable,
        String ollamaBaseUrl,
        String configuredOllamaModel,
        List<String> installedOllamaModels
) {}
