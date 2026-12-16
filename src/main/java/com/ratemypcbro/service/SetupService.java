package com.ratemypcbro.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.ratemypcbro.dto.LocalAppConfig;
import com.ratemypcbro.dto.SetupSaveRequest;
import com.ratemypcbro.dto.SetupStatusResponse;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Manages local user configuration persisted at {@code ~/.ratemypcbro/config.json}
 * and inspects local Ollama availability for the First-Run Setup Wizard.
 */
@Slf4j
@Service
public class SetupService {

    private final AiOrchestrator aiOrchestrator;
    private final ProxyAiProvider proxyAiProvider;
    private final WebScraper webScraper;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final Path configPath;

    @Value("${spring.ai.openai.base-url:https://openrouter.ai/api}")
    private String openRouterBaseUrl = "https://openrouter.ai/api";

    @Value("${spring.ai.openai.chat.options.model:deepseek/deepseek-v4-flash}")
    private String defaultOpenRouterModel = "deepseek/deepseek-v4-flash";

    @Value("${spring.ai.ollama.base-url:http://localhost:11434}")
    private String ollamaBaseUrl = "http://localhost:11434";

    @Value("${spring.ai.ollama.chat.options.model:llama3.2}")
    private String defaultOllamaModel = "llama3.2";

    private volatile LocalAppConfig currentConfig;

    @Autowired
    public SetupService(
            AiOrchestrator aiOrchestrator,
            ProxyAiProvider proxyAiProvider,
            WebScraper webScraper,
            ObjectMapper objectMapper) {
        this(
                aiOrchestrator,
                proxyAiProvider,
                webScraper,
                objectMapper,
                Path.of(System.getProperty("user.home"), ".ratemypcbro", "config.json"),
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build()
        );
    }

    SetupService(
            AiOrchestrator aiOrchestrator,
            ProxyAiProvider proxyAiProvider,
            WebScraper webScraper,
            ObjectMapper objectMapper,
            Path configPath,
            HttpClient httpClient) {
        this.aiOrchestrator = aiOrchestrator;
        this.proxyAiProvider = proxyAiProvider;
        this.webScraper = webScraper;
        this.objectMapper = objectMapper.copy().enable(SerializationFeature.INDENT_OUTPUT);
        this.configPath = configPath;
        this.httpClient = httpClient;
    }

    @PostConstruct
    public void loadSavedConfig() {
        if (!Files.exists(configPath)) {
            return;
        }
        try {
            LocalAppConfig saved = objectMapper.readValue(Files.readString(configPath), LocalAppConfig.class);
            this.currentConfig = saved;
            applyRuntimeConfig(saved);
            log.info("Loaded local setup config from {}", configPath);
        } catch (Exception e) {
            log.warn("Failed to load local config from {}: {}", configPath, e.getMessage());
        }
    }

    public SetupStatusResponse getStatus() {
        List<String> installedModels = fetchInstalledOllamaModels();
        boolean ollamaReachable = installedModels != null;
        String activeOllamaModel = (currentConfig != null && isNonBlank(currentConfig.ollamaModel()))
                ? currentConfig.ollamaModel()
                : defaultOllamaModel;
        boolean setupCompleted = (currentConfig != null && currentConfig.setupCompleted())
                || proxyAiProvider.isConfigured()
                || ollamaReachable;

        return new SetupStatusResponse(
                setupCompleted,
                aiOrchestrator.getProviderType(),
                proxyAiProvider.isConfigured(),
                webScraper.isTavilyConfigured(),
                ollamaReachable,
                ollamaBaseUrl,
                activeOllamaModel,
                installedModels != null ? installedModels : List.of()
        );
    }

    public SetupStatusResponse saveConfig(SetupSaveRequest req) {
        LocalAppConfig prev = this.currentConfig;
        AiProvider.Type provider = req.activeProvider() != null
                ? req.activeProvider()
                : aiOrchestrator.getProviderType();

        String openRouterKey = isNonBlank(req.openRouterApiKey())
                ? req.openRouterApiKey().trim()
                : (prev != null ? prev.openRouterApiKey() : null);

        String openRouterModel = isNonBlank(req.openRouterModel())
                ? req.openRouterModel().trim()
                : (prev != null && isNonBlank(prev.openRouterModel()) ? prev.openRouterModel() : defaultOpenRouterModel);

        String tavilyKey = isNonBlank(req.tavilyApiKey())
                ? req.tavilyApiKey().trim()
                : (prev != null ? prev.tavilyApiKey() : null);

        String ollamaModel = isNonBlank(req.ollamaModel())
                ? req.ollamaModel().trim()
                : (prev != null && isNonBlank(prev.ollamaModel()) ? prev.ollamaModel() : defaultOllamaModel);

        LocalAppConfig updated = new LocalAppConfig(
                provider,
                openRouterKey,
                openRouterModel,
                tavilyKey,
                ollamaBaseUrl,
                ollamaModel,
                true
        );

        applyRuntimeConfig(updated);
        persistConfig(updated);
        this.currentConfig = updated;
        return getStatus();
    }

    public Map<String, Object> pullOllamaModel(String requestedModel) {
        String model = isNonBlank(requestedModel) ? requestedModel.trim() : defaultOllamaModel;
        try {
            String body = objectMapper.writeValueAsString(Map.of("name", model, "stream", false));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(ollamaBaseUrl + "/api/pull"))
                    .timeout(Duration.ofMinutes(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return Map.of("status", "success", "model", model);
            }
            return Map.of("status", "error", "model", model, "message", "Ollama returned HTTP " + response.statusCode());
        } catch (Exception e) {
            return Map.of("status", "error", "model", model, "message", e.getMessage());
        }
    }

    private void applyRuntimeConfig(LocalAppConfig config) {
        if (config.activeProvider() != null) {
            aiOrchestrator.setProviderType(config.activeProvider());
        }
        if (isNonBlank(config.openRouterApiKey())) {
            String model = isNonBlank(config.openRouterModel()) ? config.openRouterModel() : defaultOpenRouterModel;
            proxyAiProvider.updateCredentials(openRouterBaseUrl, config.openRouterApiKey(), model);
        }
        if (isNonBlank(config.tavilyApiKey())) {
            webScraper.setTavilyApiKey(config.tavilyApiKey());
        }
    }

    private void persistConfig(LocalAppConfig config) {
        try {
            if (configPath.getParent() != null) {
                Files.createDirectories(configPath.getParent());
            }
            Files.writeString(configPath, objectMapper.writeValueAsString(config));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to persist local config to " + configPath, e);
        }
    }

    private List<String> fetchInstalledOllamaModels() {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(ollamaBaseUrl + "/api/tags"))
                    .timeout(Duration.ofSeconds(2))
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return null;
            }
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode modelsNode = root.path("models");
            List<String> names = new ArrayList<>();
            if (modelsNode.isArray()) {
                for (JsonNode model : modelsNode) {
                    String name = model.path("name").asText();
                    if (isNonBlank(name)) {
                        names.add(name);
                    }
                }
            }
            return names;
        } catch (Exception e) {
            return null;
        }
    }

    private boolean isNonBlank(String value) {
        return value != null && !value.isBlank();
    }
}
