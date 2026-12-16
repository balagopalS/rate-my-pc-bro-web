import {
  ChatResponse,
  GeneralVerdict,
  PcSpecs,
  ProviderType,
  SetupSaveRequest,
  SetupStatusResponse,
  SoftwareVerdict,
} from './types';

const BASE = '/api/ratemypcbro';

async function requestJson<T>(url: string, init?: RequestInit): Promise<T> {
  const res = await fetch(url, init);
  if (!res.ok) {
    const text = await res.text();
    throw new Error(text || `HTTP ${res.status}`);
  }
  return res.json() as Promise<T>;
}

export const api = {
  getSpecs: () => requestJson<PcSpecs>(`${BASE}/specs`),

  getSetupStatus: () => requestJson<SetupStatusResponse>(`${BASE}/setup/status`),

  saveSetup: (payload: SetupSaveRequest) =>
    requestJson<SetupStatusResponse>(`${BASE}/setup/save`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    }),

  pullOllamaModel: (model?: string) =>
    requestJson<{ status: string; model: string; message?: string }>(
      `${BASE}/setup/ollama/pull${model ? `?model=${encodeURIComponent(model)}` : ''}`,
      { method: 'POST' },
    ),

  toggleProvider: (type: ProviderType) =>
    requestJson<{ status: string; active_provider: ProviderType }>(
      `${BASE}/config/provider?type=${type}`,
      { method: 'POST' },
    ),

  clearCache: () =>
    requestJson<{ status: string; entries_removed: number }>(`${BASE}/config/cache/clear`, {
      method: 'POST',
    }),

  getGeneralVerdict: (requestId?: string) => {
    const query = requestId ? `?requestId=${encodeURIComponent(requestId)}` : '';
    return requestJson<GeneralVerdict>(`${BASE}${query}`);
  },

  getSoftwareVerdict: (type: string, name: string, notes?: string, requestId?: string) => {
    const params = new URLSearchParams({ type, name });
    if (notes?.trim()) params.set('notes', notes.trim());
    if (requestId) params.set('requestId', requestId);
    return requestJson<SoftwareVerdict>(`${BASE}/software?${params.toString()}`);
  },

  sendChat: (message: string, sessionId?: string | null, requestId?: string) => {
    const query = requestId ? `?requestId=${encodeURIComponent(requestId)}` : '';
    return requestJson<ChatResponse>(`${BASE}/chat${query}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ sessionId: sessionId ?? null, message }),
    });
  },

  getProgress: (requestId: string) =>
    requestJson<{ steps: string[] }>(
      `${BASE}/progress?requestId=${encodeURIComponent(requestId)}`,
    ),

  clearChat: (sessionId: string) =>
    requestJson<{ status: string; sessionId: string }>(
      `${BASE}/chat/${encodeURIComponent(sessionId)}`,
      { method: 'DELETE' },
    ),
};
