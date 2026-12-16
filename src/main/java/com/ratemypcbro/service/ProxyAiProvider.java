package com.ratemypcbro.service;

import com.ratemypcbro.service.tools.GeneralHardwareTools;
import com.ratemypcbro.service.tools.SoftwareAnalysisTools;
import com.ratemypcbro.service.tools.WebSearchFallbackTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ProxyAiProvider extends AbstractChatClientAiProvider {

    private volatile boolean configured;

    public ProxyAiProvider(
            @Qualifier("openAiChatClient") ChatClient chatClient,
            ChatMemory chatMemory,
            InstructionService instructionService,
            GeneralHardwareTools generalHardwareTools,
            SoftwareAnalysisTools softwareAnalysisTools,
            WebSearchFallbackTools webSearchFallbackTools,
            @Value("${spring.ai.openai.api-key:not-configured}") String initialApiKey) {
        super(
                chatClient,
                chatMemory,
                instructionService,
                generalHardwareTools,
                softwareAnalysisTools,
                webSearchFallbackTools,
                "Proxy API Provider",
                "Respond with only a single rocket emoji if you can hear me."
        );
        this.configured = initialApiKey != null
                && !initialApiKey.isBlank()
                && !"not-configured".equals(initialApiKey)
                && !"test-openrouter-key".equals(initialApiKey);
    }

    public boolean isConfigured() {
        return configured;
    }

    /**
     * Rebuilds the underlying OpenAI-compatible {@link ChatClient} at runtime when credentials change.
     */
    public void updateCredentials(String baseUrl, String apiKey, String model) {
        if (apiKey == null || apiKey.isBlank()) {
            return;
        }
        OpenAiApi api = OpenAiApi.builder()
                .baseUrl(baseUrl)
                .apiKey(apiKey.trim())
                .build();
        OpenAiChatModel chatModel = OpenAiChatModel.builder()
                .openAiApi(api)
                .defaultOptions(OpenAiChatOptions.builder().model(model).build())
                .build();
        updateChatClient(ChatClient.builder(chatModel)
                .defaultAdvisors(new SimpleLoggerAdvisor())
                .build());
        this.configured = true;
    }
}
