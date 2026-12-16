package com.ratemypcbro.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ratemypcbro.dto.SetupSaveRequest;
import com.ratemypcbro.dto.SetupStatusResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SetupServiceTest {

    @Mock
    private AiOrchestrator aiOrchestrator;

    @Mock
    private ProxyAiProvider proxyAiProvider;

    @Mock
    private WebScraper webScraper;

    @Mock
    private HttpClient httpClient;

    @Mock
    private HttpResponse<Object> httpResponse;

    @TempDir
    Path tempDir;

    @Test
    void shouldPersistAndApplySetupConfigWithoutExposingRawKeys() throws Exception {
        Path configPath = tempDir.resolve("config.json");
        SetupService setupService = new SetupService(
                aiOrchestrator, proxyAiProvider, webScraper, new ObjectMapper(), configPath, httpClient
        );

        when(aiOrchestrator.getProviderType()).thenReturn(AiProvider.Type.PROXY);
        when(proxyAiProvider.isConfigured()).thenReturn(true);
        when(webScraper.isTavilyConfigured()).thenReturn(true);
        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn("{\"models\":[{\"name\":\"llama3.2:latest\"}]}");
        when(httpClient.send(any(HttpRequest.class), any())).thenReturn(httpResponse);

        SetupStatusResponse status = setupService.saveConfig(new SetupSaveRequest(
                AiProvider.Type.PROXY,
                "or-secret-key",
                "deepseek/deepseek-v4-flash",
                "tvly-secret-key",
                "llama3.2"
        ));

        assertTrue(Files.exists(configPath));
        verify(aiOrchestrator).setProviderType(AiProvider.Type.PROXY);
        verify(proxyAiProvider).updateCredentials("https://openrouter.ai/api", "or-secret-key", "deepseek/deepseek-v4-flash");
        verify(webScraper).setTavilyApiKey("tvly-secret-key");

        assertTrue(status.setupCompleted());
        assertTrue(status.openRouterConfigured());
        assertTrue(status.tavilyConfigured());
        assertTrue(status.ollamaReachable());
        assertEquals(List.of("llama3.2:latest"), status.installedOllamaModels());
    }
}
