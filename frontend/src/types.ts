export type ProviderType = 'LOCAL' | 'PROXY';

export interface PcSpecs {
  os?: string;
  computerModel?: string;
  processor?: string;
  cpuDetails?: string;
  graphicsCard?: string;
  vram?: string;
  displays?: string;
  totalMemory?: string;
  ramDetails?: string;
  storage?: string;
  motherboard?: string;
  powerSource?: string;
}

export interface ToolCallTrace {
  step: number;
  toolName: string;
  query: string;
  searchDepth?: string;
  includeDomains?: string[];
  summary?: string;
  durationMs: number;
  timestamp: string;
}

export interface GeneralVerdict {
  rating: number;
  verdict: string;
  review: string;
  breakdown?: {
    cpuScore: number;
    gpuScore: number;
    ramScore: number;
    estimatedPerformance: string;
  };
  reflectedSpecs?: PcSpecs;
  recommendations?: string[];
  citations?: string[];
  toolCallTrace?: ToolCallTrace[];
}

export interface SoftwareVerdict {
  software: string;
  score: string;
  verdict: string;
  performance_notes: string;
  fpsEstimates?: {
    fhd_1080p?: string;
    qhd_1440p?: string;
    uhd_4k?: string;
  };
  recommendedSettings?: string;
  potentialBottlenecks?: string[];
  detailedAnalysis?: string;
  citations?: string[];
  coverImageUrl?: string;
  toolCallTrace?: ToolCallTrace[];
}

export interface ChatResponse {
  sessionId: string;
  reply: string;
  toolCallTrace?: ToolCallTrace[];
}

export interface SetupStatusResponse {
  setupCompleted: boolean;
  activeProvider: ProviderType;
  openRouterConfigured: boolean;
  tavilyConfigured: boolean;
  ollamaReachable: boolean;
  ollamaBaseUrl: string;
  configuredOllamaModel: string;
  installedOllamaModels: string[];
}

export interface SetupSaveRequest {
  activeProvider: ProviderType;
  openRouterApiKey?: string;
  openRouterModel?: string;
  tavilyApiKey?: string;
  ollamaModel?: string;
}
