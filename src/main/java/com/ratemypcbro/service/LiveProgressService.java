package com.ratemypcbro.service;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Lightweight per-request progress feed so the UI can display live OSHI, RAG, and @Tool steps
 * while an AI request is in flight.
 */
@Service
public class LiveProgressService {

    private final Map<String, List<String>> progressByRequest = new ConcurrentHashMap<>();

    public void start(String requestId, String initialStep) {
        if (requestId == null || requestId.isBlank()) {
            return;
        }
        List<String> steps = new CopyOnWriteArrayList<>();
        if (initialStep != null && !initialStep.isBlank()) {
            steps.add(initialStep);
        }
        progressByRequest.put(requestId, steps);
    }

    public void addStep(String requestId, String step) {
        if (requestId == null || requestId.isBlank() || step == null || step.isBlank()) {
            return;
        }
        progressByRequest.computeIfAbsent(requestId, ignored -> new CopyOnWriteArrayList<>()).add(step);
    }

    public List<String> getSteps(String requestId) {
        if (requestId == null || requestId.isBlank()) {
            return List.of();
        }
        List<String> steps = progressByRequest.get(requestId);
        return steps != null ? List.copyOf(steps) : List.of();
    }

    public void clear(String requestId) {
        if (requestId != null && !requestId.isBlank()) {
            progressByRequest.remove(requestId);
        }
    }
}
