package com.ratemypcbro.dto;

import com.ratemypcbro.service.AiProvider;

/**
 * Persisted local user configuration stored at {@code ~/.ratemypcbro/config.json}.
 */
public record LocalAppConfig(
        AiProvider.Type activeProvider,
        String openRouterApiKey,
        String openRouterModel,
        String tavilyApiKey,
        String ollamaBaseUrl,
        String ollamaModel,
        boolean setupCompleted
) {}
