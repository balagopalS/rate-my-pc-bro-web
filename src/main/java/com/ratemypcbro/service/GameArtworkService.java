package com.ratemypcbro.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fetches official HD game header artwork from the public Steam Store search API (no API key required).
 */
@Slf4j
@Service
public class GameArtworkService {

    private static final String STEAM_SEARCH_URL = "https://store.steampowered.com/api/storesearch/?l=english&cc=US&term=";
    private static final String STEAM_APPDETAILS_URL = "https://store.steampowered.com/api/appdetails?appids=";

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, Optional<String>> cache = new ConcurrentHashMap<>();

    public String findCoverImageUrl(String softwareName, String type) {
        if (softwareName == null || softwareName.isBlank()) {
            return null;
        }
        if (type != null && !"game".equalsIgnoreCase(type.trim())) {
            return null;
        }
        String key = softwareName.trim().toLowerCase();
        return cache.computeIfAbsent(key, k -> Optional.ofNullable(fetchFromSteam(softwareName.trim())))
                .orElse(null);
    }

    private String fetchFromSteam(String gameName) {
        try {
            String url = STEAM_SEARCH_URL + URLEncoder.encode(gameName, StandardCharsets.UTF_8);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return null;
            }
            JsonNode items = objectMapper.readTree(response.body()).path("items");
            if (items.isArray() && !items.isEmpty()) {
                JsonNode first = items.get(0);
                long appId = first.path("id").asLong(0);
                String tinyImage = first.path("tiny_image").asText(null);
                if (appId > 0) {
                    String hdHeader = fetchAppDetailsHeader(appId);
                    if (hdHeader != null && !hdHeader.isBlank()) {
                        return hdHeader;
                    }
                }
                if (tinyImage != null && !tinyImage.isBlank()) {
                    return tinyImage;
                }
            }
        } catch (Exception e) {
            log.debug("Steam artwork lookup skipped for '{}': {}", gameName, e.getMessage());
        }
        return null;
    }

    private String fetchAppDetailsHeader(long appId) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(STEAM_APPDETAILS_URL + appId))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return null;
            }
            JsonNode appNode = objectMapper.readTree(response.body()).path(String.valueOf(appId));
            if (appNode.path("success").asBoolean(false)) {
                return appNode.path("data").path("header_image").asText(null);
            }
        } catch (Exception e) {
            log.debug("Steam appdetails lookup skipped for appId {}: {}", appId, e.getMessage());
        }
        return null;
    }
}
