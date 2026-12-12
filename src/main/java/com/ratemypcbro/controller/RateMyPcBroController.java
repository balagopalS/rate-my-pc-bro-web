package com.ratemypcbro.controller;

import com.ratemypcbro.dto.ChatRequest;
import com.ratemypcbro.dto.ChatResponse;
import com.ratemypcbro.dto.GeneralVerdict;
import com.ratemypcbro.dto.PcSpecs;
import com.ratemypcbro.dto.SoftwareVerdict;
import com.ratemypcbro.service.AgentToolService;
import com.ratemypcbro.service.AiOrchestrator;
import com.ratemypcbro.service.AiProvider;
import com.ratemypcbro.service.PcSpecService;
import com.ratemypcbro.service.WebScraper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import java.net.InetAddress;

@Slf4j
@RestController
@RequestMapping("/ratemypcbro")
@RequiredArgsConstructor
public class RateMyPcBroController {

    private final PcSpecService pcSpecService;
    private final AiOrchestrator aiOrchestrator;
    private final WebScraper webScraper;
    private final AgentToolService agentToolService;

    @GetMapping
    //this returns a general verdict for the local pc
    public ResponseEntity<GeneralVerdict> getGeneralVerdict() {
        PcSpecs specs = pcSpecService.getLocalPcSpecs();
        GeneralVerdict result = aiOrchestrator.getGeneralVerdict(specs);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/software")
    //this returns a software verdict for the local pc for a given software and type
    public ResponseEntity<SoftwareVerdict> getSoftwareVerdict(
            @RequestParam String type,
            @RequestParam String name,
            @RequestParam(required = false) String notes,
            @RequestParam(required = false, name = "caller_id") String callerId) {
        String clientIdentity = (callerId != null && !callerId.isBlank()) ? callerId.trim() : "DEFAULT_CLIENT";
        log.info(
            "📱 [Software Verdict Request] App: '{}', Type: '{}', CallerID: '{}', Notes: '{}'",
            name, type, clientIdentity, notes != null ? notes : "None"
        );
        PcSpecs specs = pcSpecService.getLocalPcSpecs();
        SoftwareVerdict result = aiOrchestrator.getSoftwareRunScore(specs, type, name, notes);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(@Valid @RequestBody ChatRequest request) {
        PcSpecs specs = pcSpecService.getLocalPcSpecs();
        ChatResponse response = aiOrchestrator.chat(request.sessionId(), specs, request.message());
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/chat/{sessionId}")
    public ResponseEntity<Map<String, String>> clearChatSession(@PathVariable String sessionId) {
        aiOrchestrator.clearChatSession(sessionId);
        return ResponseEntity.ok(Map.of(
                "status", "cleared",
                "sessionId", sessionId
        ));
    }

    @PostMapping("/config/provider")
    //this is used to toggle between different ai providers can be PROXY or LOCAL
    public ResponseEntity<Map<String, String>> toggleProvider(@RequestParam AiProvider.Type type, HttpServletRequest request) {
        if (!isLocalRequest(request)) return ResponseEntity.status(403).body(Map.of("status", "forbidden"));
        aiOrchestrator.setProviderType(type);
        return ResponseEntity.ok(Map.of(
            "status", "success",
            "active_provider", type.name()
        ));
    }

    @GetMapping("/config/provider")
    //this is used to get the current ai provider
    public ResponseEntity<Map<String, String>> getProvider() {
        return ResponseEntity.ok(Map.of(
            "active_provider", aiOrchestrator.getProviderType().name()
        ));
    }

    @PostMapping("/config/cache/clear")
    //this endpoint clears the in-memory web scraping & hardware baseline cache
    public ResponseEntity<Map<String, Object>> clearCache(HttpServletRequest request) {
        if (!isLocalRequest(request)) return ResponseEntity.status(403).body(Map.of("status", "forbidden"));
        int scraperCleared = webScraper.clearCache();
        int baselineCleared = agentToolService.clearCache();
        return ResponseEntity.ok(Map.of(
            "status", "success",
            "message", "Web scraping & hardware baseline caches cleared successfully",
            "entries_removed", scraperCleared + baselineCleared
        ));
    }

    private boolean isLocalRequest(HttpServletRequest request) {
        try {
            return InetAddress.getByName(request.getRemoteAddr()).isLoopbackAddress();
        } catch (Exception ignored) {
            return false;
        }
    }

    @GetMapping("/health")
    //this is used to check the health of the ai 
    public ResponseEntity<Map<String, String>> healthCheck() {
        String result = aiOrchestrator.testAi();
        return ResponseEntity.ok(Map.of(
            "status", "AI is reachable",
            "response", result,
            "active_provider", aiOrchestrator.getProviderType().name()
        ));
    }
}
