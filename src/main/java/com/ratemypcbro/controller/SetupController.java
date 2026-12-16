package com.ratemypcbro.controller;

import com.ratemypcbro.dto.SetupSaveRequest;
import com.ratemypcbro.dto.SetupStatusResponse;
import com.ratemypcbro.service.SetupService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.InetAddress;
import java.util.Map;

@RestController
@RequestMapping("/ratemypcbro/setup")
@RequiredArgsConstructor
public class SetupController {

    private final SetupService setupService;

    @GetMapping("/status")
    public ResponseEntity<SetupStatusResponse> getStatus(HttpServletRequest request) {
        if (!isLocalRequest(request)) {
            return ResponseEntity.status(403).build();
        }
        return ResponseEntity.ok(setupService.getStatus());
    }

    @PostMapping("/save")
    public ResponseEntity<SetupStatusResponse> saveConfig(
            @RequestBody SetupSaveRequest body,
            HttpServletRequest request) {
        if (!isLocalRequest(request)) {
            return ResponseEntity.status(403).build();
        }
        return ResponseEntity.ok(setupService.saveConfig(body));
    }

    @PostMapping("/ollama/pull")
    public ResponseEntity<Map<String, Object>> pullOllamaModel(
            @RequestParam(required = false) String model,
            HttpServletRequest request) {
        if (!isLocalRequest(request)) {
            return ResponseEntity.status(403).body(Map.of("status", "forbidden"));
        }
        return ResponseEntity.ok(setupService.pullOllamaModel(model));
    }

    private boolean isLocalRequest(HttpServletRequest request) {
        try {
            return InetAddress.getByName(request.getRemoteAddr()).isLoopbackAddress();
        } catch (Exception ignored) {
            return false;
        }
    }
}
