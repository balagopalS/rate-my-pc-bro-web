package com.ratemypcbro.controller;

import com.ratemypcbro.context.LiveProgressContext;
import com.ratemypcbro.dto.ChatRequest;
import com.ratemypcbro.dto.ChatResponse;
import com.ratemypcbro.dto.GeneralVerdict;
import com.ratemypcbro.dto.PcSpecs;
import com.ratemypcbro.dto.SoftwareVerdict;
import com.ratemypcbro.service.AgentToolService;
import com.ratemypcbro.service.AiOrchestrator;
import com.ratemypcbro.service.AiProvider;
import com.ratemypcbro.service.GameArtworkService;
import com.ratemypcbro.service.LiveProgressService;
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
    private final LiveProgressService liveProgressService;
    private final GameArtworkService gameArtworkService;

    @GetMapping("/specs")
    public ResponseEntity<PcSpecs> getLocalSpecs() {
        return ResponseEntity.ok(pcSpecService.getLocalPcSpecs());
    }

    @GetMapping
    //this returns a general verdict for the local pc
    public ResponseEntity<GeneralVerdict> getGeneralVerdict(
            @RequestParam(required = false) String requestId) {
        liveProgressService.start(requestId, "🔍 Inspecting PC hardware via OSHI...");
        LiveProgressContext.setRequestId(requestId);
        try {
            PcSpecs specs = pcSpecService.getLocalPcSpecs();
            liveProgressService.addStep(requestId, "🌐 Fetching hardware baseline & invoking AI verdict...");
            GeneralVerdict result = aiOrchestrator.getGeneralVerdict(specs);
            return ResponseEntity.ok(result);
        } finally {
            LiveProgressContext.clear();
            liveProgressService.clear(requestId);
        }
    }

    @GetMapping("/software")
    //this returns a software verdict for the local pc for a given software and type
    public ResponseEntity<SoftwareVerdict> getSoftwareVerdict(
            @RequestParam String type,
            @RequestParam String name,
            @RequestParam(required = false) String notes,
            @RequestParam(required = false, name = "caller_id") String callerId,
            @RequestParam(required = false) String requestId) {
        String clientIdentity = (callerId != null && !callerId.isBlank()) ? callerId.trim() : "DEFAULT_CLIENT";
        log.info(
            "📱 [Software Verdict Request] App: '{}', Type: '{}', CallerID: '{}', Notes: '{}'",
            name, type, clientIdentity, notes != null ? notes : "None"
        );
        liveProgressService.start(requestId, "🔍 Inspecting PC hardware via OSHI...");
        LiveProgressContext.setRequestId(requestId);
        try {
            PcSpecs specs = pcSpecService.getLocalPcSpecs();
            liveProgressService.addStep(requestId, "🌐 Grounding specs for " + name + " & invoking AI...");
            SoftwareVerdict result = aiOrchestrator.getSoftwareRunScore(specs, type, name, notes);
            if (result != null && (result.getCoverImageUrl() == null || result.getCoverImageUrl().isBlank())) {
                result.setCoverImageUrl(gameArtworkService.findCoverImageUrl(name, type));
            }
            return ResponseEntity.ok(result);
        } finally {
            LiveProgressContext.clear();
            liveProgressService.clear(requestId);
        }
    }

    @PostMapping("/chat")
    public ResponseEntity<ChatResponse> chat(
            @Valid @RequestBody ChatRequest request,
            @RequestParam(required = false) String requestId) {
        liveProgressService.start(requestId, "🔍 Loading PC specs & conversation memory...");
        LiveProgressContext.setRequestId(requestId);
        try {
            PcSpecs specs = pcSpecService.getLocalPcSpecs();
            liveProgressService.addStep(requestId, "🧠 Thinking & running hardware/software @Tools...");
            ChatResponse response = aiOrchestrator.chat(request.sessionId(), specs, request.message());
            return ResponseEntity.ok(response);
        } finally {
            LiveProgressContext.clear();
            liveProgressService.clear(requestId);
        }
    }

    @GetMapping("/progress")
    public ResponseEntity<Map<String, Object>> getProgress(@RequestParam String requestId) {
        return ResponseEntity.ok(Map.of("steps", liveProgressService.getSteps(requestId)));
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
