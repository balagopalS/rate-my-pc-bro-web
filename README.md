# Rate My PC Bro API

AI-powered hardware analysis, performance prediction, and multi-turn conversational assistant built with Java 21, Spring Boot 3.5, and Spring AI 1.1.8.

## Overview

Rate My PC Bro inspects host system specifications using OSHI (Operating System and Hardware Information) and generates structured hardware appraisals, software performance verdicts, and multi-turn follow-up chat responses using Large Language Models (LLMs). It features scoped Spring AI `@Tool` suites for live web lookup (via Tavily AI Search & Jsoup), cached hardware baselines, and `ToolContext`-based execution tracing.

---

## Application Architecture Flowchart

```mermaid
flowchart TD
    Client(["HTTP Client / API Consumer"]) -->|GET /ratemypcbro| Controller["RateMyPcBroController"]
    Client -->|GET /ratemypcbro/software| Controller
    Client -->|POST /ratemypcbro/chat| Controller

    subgraph Hardware Discovery Layer
        Controller -->|Fetch Host Specs| PcSpecService["PcSpecService (OSHI Core)"]
        PcSpecService -->|Discovered Specs| SpecsDTO["PcSpecs Object"]
    end

    subgraph AI Orchestration & Tool Execution
        Controller -->|Pass Specs & User Intent| AiOrchestrator["AiOrchestrator"]
        AiOrchestrator -->|Pre-Grounding Cache| AgentToolService["AgentToolService (Hardware Baselines)"]
        AiOrchestrator -->|Check Active Engine| Config{"Provider Mode"}
        
        Config -->|LOCAL| OllamaProvider["OllamaAiProvider (Local LLM)"]
        Config -->|PROXY| ProxyProvider["ProxyAiProvider (OpenRouter API)"]

        OllamaProvider --> BaseProvider["AbstractChatClientAiProvider"]
        ProxyProvider --> BaseProvider

        BaseProvider -->|Multi-Turn Memory| ChatMemory["MessageChatMemoryAdvisor (ChatMemory)"]
        BaseProvider -->|Scoped @Tool Calling| ToolSuites["GeneralHardwareTools / SoftwareAnalysisTools / WebSearchFallbackTools"]
        ToolSuites -->|Tracked Search| ToolTraceSupport["ToolTraceSupport (ToolContext)"]
        ToolTraceSupport -->|Web Search Query| WebScraper["WebScraper (Tavily AI Search)"]
    end

    subgraph Structured Output & Response
        BaseProvider -->|Structured Output Mapping| DTOBuilder["Spring AI .entity(...)"]
        DTOBuilder -->|GeneralVerdict / SoftwareVerdict / ChatResponse| VerdictResult["Response DTO"]
        ToolTraceSupport -->|Attach Tool Call Traces| VerdictResult
        VerdictResult -->|JSON Response| Client
    end
```

---

## Key Architectural Principles

1. **Zero-DB Operation**: Hardware specs are captured per request via OSHI, and multi-turn chat sessions use in-memory `MessageWindowChatMemory` partitioned by `sessionId`.
2. **Automated Hardware Discovery**: Uses OSHI to inspect CPU topology, GPU, VRAM, memory configuration, displays, motherboard, storage, and power sources.
3. **Hybrid RAG & Scoped `@Tool` Calling**: Combines parallel `CompletableFuture` pre-grounding (`AgentToolService`) with domain-scoped Spring AI `@Tool` suites (`GeneralHardwareTools`, `SoftwareAnalysisTools`, `WebSearchFallbackTools`).
4. **Decoupled Dual Provider**: Runtime toggling (`AtomicReference`) between local inference (`LOCAL` via Ollama) and external proxy inference (`PROXY` via OpenRouter API), sharing one `AbstractChatClientAiProvider`.
5. **Thread-Safe `ToolContext` Tracing**: Passes a per-request trace list through Spring AI `ToolContext` (hidden from the LLM) to record executed tool names, queries, latency, and snippet previews without `ThreadLocal` state.

---

## Technology Stack

- **Language**: Java 21 (LTS)
- **Framework**: Spring Boot 3.5.13
- **AI Framework**: Spring AI 1.1.8
- **Hardware Inspection**: OSHI (Operating System and Hardware Information)
- **Web Retrieval**: Tavily AI Search API & Jsoup
- **API Documentation**: SpringDoc OpenAPI (Swagger UI)
- **Build Tool**: Maven

---

## Getting Started

### Prerequisites

- **JDK 21** or higher.
- **Ollama** (required for local AI inference).
- **Llama 3.1 Model**:
  ```bash
  ollama pull llama3.1
  ```

### Running the Application

Execute using the Maven wrapper:

```bash
./mvnw spring-boot:run
```

The application runs on `http://localhost:8081/api`.

### API Documentation (Swagger)

Runtime API documentation is available at:
- `http://localhost:8081/api/swagger-ui/index.html`

---

## API Reference

### Hardware Verdicts

#### 1. General System Verdict
Analyzes system hardware specifications and returns an overall rating, hardware breakdown, recommendations, and tool execution traces.
- **Endpoint**: `GET /ratemypcbro`
- **Response**: `GeneralVerdict` JSON

#### 2. Software Performance Verdict
Predicts performance for a specific application or game on the current hardware configuration.
- **Endpoint**: `GET /ratemypcbro/software`
- **Query Parameters**:
  - `type` (required): Application category (e.g., `game`, `productivity`).
  - `name` (required): Application name (e.g., `Cyberpunk 2077`, `Blender`).
  - `notes` (optional): Additional user context (e.g., `1440p High settings`).
- **Response**: `SoftwareVerdict` JSON

### Multi-Turn Chat

#### 1. Send Chat Message
Starts a new conversation (when `sessionId` is omitted) or continues an existing session using `MessageChatMemoryAdvisor`, with detected `PcSpecs` and live `@Tool` calling.
- **Endpoint**: `POST /ratemypcbro/chat`
- **Body**: `{ "sessionId": "<optional-uuid>", "message": "Can my PC run Forza Horizon 6 at 1440p?" }`
- **Response**: `ChatResponse` JSON (`sessionId`, `reply`, `toolCallTrace`)

#### 2. Clear Chat Session
Clears conversation history for a given session ID.
- **Endpoint**: `DELETE /ratemypcbro/chat/{sessionId}`

### Configuration & Cache Management

#### 1. Toggle AI Provider
Switches active AI provider at runtime (`LOCAL` or `PROXY`).
- **Endpoint**: `POST /ratemypcbro/config/provider?type={LOCAL|PROXY}`

#### 2. Get Active AI Provider
Retrieves current active AI provider mode.
- **Endpoint**: `GET /ratemypcbro/config/provider`

#### 3. Clear System Caches
Clears in-memory web scraping and hardware baseline lookup caches.
- **Endpoint**: `POST /ratemypcbro/config/cache/clear`
