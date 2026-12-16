package com.ratemypcbro.dto;

import com.ratemypcbro.service.AiProvider;

/**
 * Payload submitted by the First-Run Setup Wizard or Settings panel.
 */
public record SetupSaveRequest(
        AiProvider.Type activeProvider,
        String openRouterApiKey,
        String openRouterModel,
        String tavilyApiKey,
        String ollamaModel
) {}
