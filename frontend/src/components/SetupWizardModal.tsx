import { useState } from 'react';
import { Cloud, Cpu, Download, KeyRound, CheckCircle2, AlertCircle, X } from 'lucide-react';
import { api } from '../api';
import { ProviderType, SetupStatusResponse } from '../types';

interface Props {
  status: SetupStatusResponse;
  allowClose: boolean;
  onClose: () => void;
  onSaved: (nextStatus: SetupStatusResponse) => void;
}

export function SetupWizardModal({ status, allowClose, onClose, onSaved }: Props) {
  const [provider, setProvider] = useState<ProviderType>(status.activeProvider);
  const [openRouterKey, setOpenRouterKey] = useState('');
  const [openRouterModel, setOpenRouterModel] = useState('deepseek/deepseek-v4-flash');
  const [tavilyKey, setTavilyKey] = useState('');
  const [ollamaModel, setOllamaModel] = useState(status.configuredOllamaModel || 'llama3.2');
  const [saving, setSaving] = useState(false);
  const [pulling, setPulling] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setFeedback(null);
    try {
      const updated = await api.saveSetup({
        activeProvider: provider,
        openRouterApiKey: openRouterKey || undefined,
        openRouterModel: openRouterModel || undefined,
        tavilyApiKey: tavilyKey || undefined,
        ollamaModel: ollamaModel || undefined,
      });
      onSaved(updated);
      onClose();
    } catch (err) {
      setFeedback(err instanceof Error ? err.message : 'Failed to save configuration');
    } finally {
      setSaving(false);
    }
  };

  const handlePull = async () => {
    setPulling(true);
    setFeedback('Pulling Ollama model (this may take a few minutes)...');
    try {
      const res = await api.pullOllamaModel(ollamaModel);
      if (res.status === 'success') {
        const refreshed = await api.getSetupStatus();
        onSaved(refreshed);
        setFeedback(`Pulled ${res.model} successfully!`);
      } else {
        setFeedback(res.message || 'Failed to pull model');
      }
    } catch (err) {
      setFeedback(err instanceof Error ? err.message : 'Failed to pull model');
    } finally {
      setPulling(false);
    }
  };

  return (
    <div className="modal-backdrop">
      <div className="modal-card">
        <div className="modal-header">
          <div>
            <h2>Setup Rate My PC Bro</h2>
            <p className="muted">Choose your AI engine and configure optional API keys locally.</p>
          </div>
          {allowClose && (
            <button type="button" className="icon-btn" onClick={onClose} aria-label="Close">
              <X size={18} />
            </button>
          )}
        </div>

        <form onSubmit={handleSave} className="wizard-form">
          <div className="provider-grid">
            <button
              type="button"
              className={`provider-card ${provider === 'LOCAL' ? 'active' : ''}`}
              onClick={() => setProvider('LOCAL')}
            >
              <Cpu size={20} />
              <strong>Local AI (Ollama)</strong>
              <span className="muted">Runs offline on your GPU/CPU</span>
              <span className={`pill ${status.ollamaReachable ? 'pill-ok' : 'pill-warn'}`}>
                {status.ollamaReachable ? (
                  <>
                    <CheckCircle2 size={12} /> Ollama Online
                  </>
                ) : (
                  <>
                    <AlertCircle size={12} /> Ollama Offline
                  </>
                )}
              </span>
            </button>

            <button
              type="button"
              className={`provider-card ${provider === 'PROXY' ? 'active' : ''}`}
              onClick={() => setProvider('PROXY')}
            >
              <Cloud size={20} />
              <strong>Cloud AI (OpenRouter)</strong>
              <span className="muted">Fast cloud models via your API key</span>
              <span className={`pill ${status.openRouterConfigured ? 'pill-ok' : 'pill-warn'}`}>
                {status.openRouterConfigured ? (
                  <>
                    <CheckCircle2 size={12} /> Key Configured
                  </>
                ) : (
                  <>
                    <KeyRound size={12} /> Needs API Key
                  </>
                )}
              </span>
            </button>
          </div>

          {provider === 'LOCAL' ? (
            <div className="field-group">
              <label>Ollama Model</label>
              <div className="inline-row">
                <input
                  value={ollamaModel}
                  onChange={(e) => setOllamaModel(e.target.value)}
                  placeholder="llama3.2"
                />
                <button
                  type="button"
                  className="btn-secondary"
                  disabled={!status.ollamaReachable || pulling}
                  onClick={handlePull}
                >
                  <Download size={15} /> {pulling ? 'Pulling...' : 'Pull Model'}
                </button>
              </div>
              {status.installedOllamaModels.length > 0 && (
                <small className="muted">
                  Installed: {status.installedOllamaModels.join(', ')}
                </small>
              )}
            </div>
          ) : (
            <>
              <div className="field-group">
                <label>
                  OpenRouter API Key{' '}
                  {status.openRouterConfigured && <span className="muted">(leave blank to keep existing)</span>}
                </label>
                <input
                  type="password"
                  value={openRouterKey}
                  onChange={(e) => setOpenRouterKey(e.target.value)}
                  placeholder="sk-or-v1-..."
                />
              </div>
              <div className="field-group">
                <label>OpenRouter Model</label>
                <input
                  value={openRouterModel}
                  onChange={(e) => setOpenRouterModel(e.target.value)}
                  placeholder="deepseek/deepseek-v4-flash"
                />
              </div>
            </>
          )}

          <div className="field-group">
            <label>
              Tavily Search API Key <span className="muted">(optional — Yahoo fallback used if empty)</span>
            </label>
            <input
              type="password"
              value={tavilyKey}
              onChange={(e) => setTavilyKey(e.target.value)}
              placeholder={status.tavilyConfigured ? 'Configured (leave blank to keep)' : 'tvly-...'}
            />
          </div>

          {feedback && <div className="banner-info">{feedback}</div>}

          <div className="modal-actions">
            {allowClose && (
              <button type="button" className="btn-secondary" onClick={onClose}>
                Cancel
              </button>
            )}
            <button type="submit" className="btn-primary" disabled={saving}>
              {saving ? 'Saving...' : 'Save & Continue'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
