import { useEffect, useState } from 'react';
import {
  Cpu,
  Gamepad2,
  MessageSquare,
  Settings,
  RefreshCw,
  Trash2,
  Send,
  PlusCircle,
  Sparkles,
  ExternalLink,
  AlertTriangle,
  CheckCircle2,
  Monitor,
} from 'lucide-react';
import { api } from './api';
import {
  GeneralVerdict,
  PcSpecs,
  ProviderType,
  SetupStatusResponse,
  SoftwareVerdict,
  ToolCallTrace,
} from './types';
import { SetupWizardModal } from './components/SetupWizardModal';
import { ToolTraceTimeline } from './components/ToolTraceTimeline';
import { LiveProgressCard } from './components/LiveProgressCard';

type Tab = 'audit' | 'software' | 'chat';

interface ChatMessageItem {
  role: 'user' | 'assistant';
  text: string;
  traces?: ToolCallTrace[];
}

export function App() {
  const [tab, setTab] = useState<Tab>('software');
  const [setupStatus, setSetupStatus] = useState<SetupStatusResponse | null>(null);
  const [localSpecs, setLocalSpecs] = useState<PcSpecs | null>(null);
  const [showSetup, setShowSetup] = useState(false);
  const [toast, setToast] = useState<string | null>(null);

  // PC Audit state
  const [generalVerdict, setGeneralVerdict] = useState<GeneralVerdict | null>(null);
  const [auditLoading, setAuditLoading] = useState(false);
  const [auditRequestId, setAuditRequestId] = useState<string | null>(null);

  // Software / Game Checker state
  const [appType, setAppType] = useState<'game' | 'productivity'>('game');
  const [appName, setAppName] = useState('Forza Horizon 6');
  const [appNotes, setAppNotes] = useState('');
  const [softwareVerdict, setSoftwareVerdict] = useState<SoftwareVerdict | null>(null);
  const [softwareLoading, setSoftwareLoading] = useState(false);
  const [softwareRequestId, setSoftwareRequestId] = useState<string | null>(null);

  // Chat state
  const [sessionId, setSessionId] = useState<string | null>(null);
  const [messages, setMessages] = useState<ChatMessageItem[]>([]);
  const [chatInput, setChatInput] = useState('');
  const [chatLoading, setChatLoading] = useState(false);
  const [chatRequestId, setChatRequestId] = useState<string | null>(null);

  useEffect(() => {
    api
      .getSetupStatus()
      .then((status) => {
        setSetupStatus(status);
        if (!status.setupCompleted) {
          setShowSetup(true);
        }
      })
      .catch((err) => showNotice(`Backend error: ${err.message}`));

    api
      .getSpecs()
      .then(setLocalSpecs)
      .catch(() => {});
  }, []);

  const showNotice = (msg: string) => {
    setToast(msg);
    setTimeout(() => setToast(null), 4000);
  };

  const handleToggleProvider = async () => {
    if (!setupStatus) return;
    const next: ProviderType = setupStatus.activeProvider === 'LOCAL' ? 'PROXY' : 'LOCAL';
    try {
      await api.toggleProvider(next);
      setSetupStatus({ ...setupStatus, activeProvider: next });
      showNotice(`Switched AI engine to ${next}`);
    } catch (err) {
      showNotice(err instanceof Error ? err.message : 'Failed to toggle provider');
    }
  };

  const handleClearCache = async () => {
    try {
      const res = await api.clearCache();
      showNotice(`Cleared ${res.entries_removed} cached entries`);
    } catch (err) {
      showNotice(err instanceof Error ? err.message : 'Failed to clear cache');
    }
  };

  const runAudit = async () => {
    const reqId = crypto.randomUUID();
    setAuditRequestId(reqId);
    setAuditLoading(true);
    try {
      const result = await api.getGeneralVerdict(reqId);
      setGeneralVerdict(result);
    } catch (err) {
      showNotice(err instanceof Error ? err.message : 'Audit failed');
    } finally {
      setAuditLoading(false);
      setAuditRequestId(null);
    }
  };

  const runSoftwareCheck = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!appName.trim()) return;
    const reqId = crypto.randomUUID();
    setSoftwareRequestId(reqId);
    setSoftwareLoading(true);
    try {
      const result = await api.getSoftwareVerdict(appType, appName.trim(), appNotes, reqId);
      setSoftwareVerdict(result);
    } catch (err) {
      showNotice(err instanceof Error ? err.message : 'Software check failed');
    } finally {
      setSoftwareLoading(false);
      setSoftwareRequestId(null);
    }
  };

  const handleSendChat = async (e: React.FormEvent) => {
    e.preventDefault();
    const trimmed = chatInput.trim();
    if (!trimmed || chatLoading) return;

    const reqId = crypto.randomUUID();
    setMessages((prev) => [...prev, { role: 'user', text: trimmed }]);
    setChatInput('');
    setChatRequestId(reqId);
    setChatLoading(true);

    try {
      const res = await api.sendChat(trimmed, sessionId, reqId);
      setSessionId(res.sessionId);
      setMessages((prev) => [
        ...prev,
        { role: 'assistant', text: res.reply, traces: res.toolCallTrace },
      ]);
    } catch (err) {
      showNotice(err instanceof Error ? err.message : 'Chat failed');
    } finally {
      setChatLoading(false);
      setChatRequestId(null);
    }
  };

  const handleNewChat = async () => {
    if (sessionId) {
      await api.clearChat(sessionId).catch(() => {});
    }
    setSessionId(null);
    setMessages([]);
  };

  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="brand">
          <div className="brand-badge">
            <Cpu className="brand-icon" size={22} />
          </div>
          <h1>Rate My PC</h1>
        </div>

        <div className="topbar-actions">
          {setupStatus && (
            <button
              type="button"
              className="pill-btn"
              onClick={handleToggleProvider}
              title="Click to switch between LOCAL (Ollama) and PROXY (OpenRouter)"
            >
              Engine: <strong>{setupStatus.activeProvider}</strong>
            </button>
          )}
          <button type="button" className="btn-secondary" onClick={handleClearCache}>
            <Trash2 size={15} /> Clear Cache
          </button>
          <button type="button" className="btn-secondary" onClick={() => setShowSetup(true)}>
            <Settings size={15} /> Setup
          </button>
        </div>
      </header>

      {toast && <div className="toast">{toast}</div>}

      <nav className="tabs-bar">
        <div className="tabs">
          <button
            type="button"
            className={`tab ${tab === 'audit' ? 'active' : ''}`}
            onClick={() => setTab('audit')}
          >
            <Cpu size={16} /> PC Audit
          </button>
          <button
            type="button"
            className={`tab ${tab === 'software' ? 'active' : ''}`}
            onClick={() => setTab('software')}
          >
            <Gamepad2 size={16} /> Game &amp; Software Check
          </button>
          <button
            type="button"
            className={`tab ${tab === 'chat' ? 'active' : ''}`}
            onClick={() => setTab('chat')}
          >
            <MessageSquare size={16} /> Hardware Chat
          </button>
        </div>

        {localSpecs && (
          <div className="rig-pill" title="Detected local hardware via OSHI">
            <Monitor size={14} />
            <span>{shortRigSummary(localSpecs)}</span>
          </div>
        )}
      </nav>

      <main className="content">
        {tab === 'audit' && (
          <section className="panel">
            <div className="panel-head">
              <div>
                <h2>Full System Hardware Audit</h2>
                <p className="muted">
                  Inspects your real CPU, GPU, VRAM, RAM, storage &amp; thermals via OSHI + live benchmarks.
                </p>
              </div>
              <button type="button" className="btn-primary" onClick={runAudit} disabled={auditLoading}>
                <RefreshCw size={16} className={auditLoading ? 'spin' : ''} />
                {auditLoading ? 'Analyzing PC...' : 'Analyze My PC'}
              </button>
            </div>

            <LiveProgressCard requestId={auditRequestId} label="Running live PC audit..." />

            {generalVerdict && (
              <div className="results-stack">
                <div className="score-hero card animate-in">
                  <ScoreGauge value={generalVerdict.rating} max={10} />
                  <div>
                    <h3>{generalVerdict.verdict}</h3>
                    <p>{generalVerdict.review}</p>
                  </div>
                </div>

                {generalVerdict.breakdown && (
                  <div className="card">
                    <h4>Component Scores — {generalVerdict.breakdown.estimatedPerformance}</h4>
                    <div className="bars-grid">
                      <ScoreBar label="CPU" score={generalVerdict.breakdown.cpuScore} />
                      <ScoreBar label="GPU" score={generalVerdict.breakdown.gpuScore} />
                      <ScoreBar label="RAM" score={generalVerdict.breakdown.ramScore} />
                    </div>
                  </div>
                )}

                {generalVerdict.reflectedSpecs && (
                  <div className="card">
                    <h4>Detected Hardware (OSHI)</h4>
                    <div className="specs-grid">
                      <SpecItem label="Model" value={generalVerdict.reflectedSpecs.computerModel} />
                      <SpecItem label="OS" value={generalVerdict.reflectedSpecs.os} />
                      <SpecItem label="CPU" value={generalVerdict.reflectedSpecs.processor} />
                      <SpecItem label="GPU" value={generalVerdict.reflectedSpecs.graphicsCard} />
                      <SpecItem label="VRAM" value={generalVerdict.reflectedSpecs.vram} />
                      <SpecItem
                        label="RAM"
                        value={`${generalVerdict.reflectedSpecs.totalMemory || ''} ${
                          generalVerdict.reflectedSpecs.ramDetails || ''
                        }`}
                      />
                      <SpecItem label="Storage" value={generalVerdict.reflectedSpecs.storage} />
                      <SpecItem label="Power" value={generalVerdict.reflectedSpecs.powerSource} />
                    </div>
                  </div>
                )}

                {generalVerdict.recommendations && generalVerdict.recommendations.length > 0 && (
                  <div className="card">
                    <h4>Recommendations</h4>
                    <ul>
                      {generalVerdict.recommendations.map((r, idx) => (
                        <li key={idx}>{r}</li>
                      ))}
                    </ul>
                  </div>
                )}

                <CitationsList citations={generalVerdict.citations} />
                <ToolTraceTimeline traces={generalVerdict.toolCallTrace} />
              </div>
            )}
          </section>
        )}

        {tab === 'software' && (
          <section className="panel">
            <div className="panel-head">
              <div>
                <h2>Game &amp; Software Compatibility</h2>
                <p className="muted">
                  Predicts FPS, recommended settings, and bottlenecks for any game or creative app.
                </p>
              </div>
            </div>

            <form onSubmit={runSoftwareCheck} className="software-form card">
              <div className="form-row">
                <select
                  value={appType}
                  onChange={(e) => setAppType(e.target.value as 'game' | 'productivity')}
                >
                  <option value="game">Game</option>
                  <option value="productivity">Productivity / App</option>
                </select>
                <input
                  value={appName}
                  onChange={(e) => setAppName(e.target.value)}
                  placeholder="e.g. Forza Horizon 6, Cyberpunk 2077, Blender"
                  required
                />
                <input
                  value={appNotes}
                  onChange={(e) => setAppNotes(e.target.value)}
                  placeholder="Optional notes (e.g. 1440p High)"
                />
                <button type="submit" className="btn-primary" disabled={softwareLoading}>
                  <Sparkles size={16} />
                  {softwareLoading ? 'Checking...' : 'Check Compatibility'}
                </button>
              </div>
            </form>

            <LiveProgressCard
              requestId={softwareRequestId}
              label={`Checking ${appName.trim() || 'software'} compatibility...`}
            />

            {softwareVerdict && (
              <div className="results-stack">
                <div className={`hero-banner card animate-in ${softwareVerdict.coverImageUrl ? 'has-cover' : ''}`}>
                  {softwareVerdict.coverImageUrl && (
                    <div className="hero-cover-wrap">
                      <img
                        src={softwareVerdict.coverImageUrl}
                        alt={softwareVerdict.software}
                        className="hero-cover-img"
                        onError={(e) => {
                          if (e.currentTarget.parentElement) {
                            e.currentTarget.parentElement.style.display = 'none';
                          }
                        }}
                      />
                      <div className="hero-cover-fade" />
                    </div>
                  )}
                  <div className="hero-content">
                    <ScoreGauge label={softwareVerdict.score} />
                    <div className="hero-text">
                      <div className="status-badge">
                        <CheckCircle2 size={14} /> {softwareVerdict.software} • {softwareVerdict.verdict}
                      </div>
                      <p>{softwareVerdict.performance_notes}</p>
                    </div>
                  </div>
                </div>

                {softwareVerdict.fpsEstimates && (
                  <div className="fps-grid">
                    <FpsCard label="1080p FHD" value={softwareVerdict.fpsEstimates.fhd_1080p} />
                    <FpsCard label="1440p QHD" value={softwareVerdict.fpsEstimates.qhd_1440p} />
                    <FpsCard label="4K UHD" value={softwareVerdict.fpsEstimates.uhd_4k} />
                  </div>
                )}

                {softwareVerdict.recommendedSettings && (
                  <div className="card">
                    <h4>Recommended Settings</h4>
                    <p className="settings-text">{softwareVerdict.recommendedSettings}</p>
                  </div>
                )}

                {softwareVerdict.potentialBottlenecks &&
                  softwareVerdict.potentialBottlenecks.length > 0 && (
                    <div className="card">
                      <h4>Potential Bottlenecks</h4>
                      <div className="chips-grid">
                        {softwareVerdict.potentialBottlenecks.map((b, idx) => (
                          <div key={idx} className="bottleneck-chip">
                            <AlertTriangle size={14} />
                            <span>{b}</span>
                          </div>
                        ))}
                      </div>
                    </div>
                  )}

                <CitationsList citations={softwareVerdict.citations} />
                <ToolTraceTimeline traces={softwareVerdict.toolCallTrace} />
              </div>
            )}
          </section>
        )}

        {tab === 'chat' && (
          <section className="panel chat-panel">
            <div className="panel-head">
              <div>
                <h2>Multi-Turn Hardware Chat</h2>
                <p className="muted">
                  Ask follow-up questions about upgrades, thermals, or games.{' '}
                  {sessionId && <code>Session: {sessionId.slice(0, 8)}...</code>}
                </p>
              </div>
              <button type="button" className="btn-secondary" onClick={handleNewChat}>
                <PlusCircle size={15} /> New Chat
              </button>
            </div>

            <div className="chat-log card">
              {messages.length === 0 ? (
                <div className="chat-empty muted">
                  Ask anything about your rig — e.g. &ldquo;Can I run Forza Horizon 6 at 1440p?&rdquo; or
                  &ldquo;What&rsquo;s my best RAM/SSD upgrade?&rdquo;
                </div>
              ) : (
                messages.map((m, idx) => (
                  <div key={idx} className={`chat-bubble ${m.role}`}>
                    <div className="chat-role">{m.role === 'user' ? 'You' : 'Rate My PC Bro'}</div>
                    <div className="chat-text">{m.text}</div>
                    {m.traces && <ToolTraceTimeline traces={m.traces} title="Tools Used" />}
                  </div>
                ))
              )}
              {chatLoading && (
                <LiveProgressCard requestId={chatRequestId} label="Researching & thinking..." />
              )}
            </div>

            <form onSubmit={handleSendChat} className="chat-input-row">
              <input
                value={chatInput}
                onChange={(e) => setChatInput(e.target.value)}
                placeholder="Ask a follow-up question about your PC..."
                disabled={chatLoading}
              />
              <button type="submit" className="btn-primary" disabled={chatLoading || !chatInput.trim()}>
                <Send size={16} /> Send
              </button>
            </form>
          </section>
        )}
      </main>

      {showSetup && setupStatus && (
        <SetupWizardModal
          status={setupStatus}
          allowClose={setupStatus.setupCompleted}
          onClose={() => setShowSetup(false)}
          onSaved={(next) => {
            setSetupStatus(next);
            showNotice(`Saved! Active engine: ${next.activeProvider}`);
          }}
        />
      )}
    </div>
  );
}

function ScoreGauge({
  value,
  max = 100,
  label,
}: {
  value?: number;
  max?: number;
  label?: string;
}) {
  let num = value ?? 0;
  let effectiveMax = max;
  let mainText = value !== undefined ? value.toFixed(1) : 'N/A';
  let subText = value !== undefined ? `/ ${max}` : '';

  if (label) {
    const match = label.match(/^(\d+(?:\.\d+)?)\s*\/\s*(\d+)$/);
    if (match) {
      num = parseFloat(match[1]);
      effectiveMax = parseFloat(match[2]);
      mainText = match[1];
      subText = `/ ${match[2]}`;
    } else if (/^\d+(\.\d+)?$/.test(label.trim())) {
      num = parseFloat(label.trim());
      effectiveMax = num <= 10 ? 10 : 100;
      mainText = label.trim();
      subText = `/ ${effectiveMax}`;
    } else {
      mainText = label;
      subText = '';
      num = 0;
    }
  }

  const pct = effectiveMax > 0 ? Math.min(100, Math.max(0, (num / effectiveMax) * 100)) : 0;
  const radius = 44;
  const circumference = 2 * Math.PI * radius;
  const dashOffset = circumference * (1 - pct / 100);

  return (
    <div className="score-gauge" aria-label={`Score ${mainText} ${subText}`}>
      <svg viewBox="0 0 108 108" className="score-gauge-svg">
        <defs>
          <linearGradient id="scoreGrad" x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stopColor="#f2cd5d" />
            <stop offset="55%" stopColor="#dea54b" />
            <stop offset="100%" stopColor="#86a59c" />
          </linearGradient>
        </defs>
        <circle cx="54" cy="54" r={radius} className="score-gauge-track" />
        <circle
          cx="54"
          cy="54"
          r={radius}
          className="score-gauge-arc"
          strokeDasharray={circumference}
          strokeDashoffset={dashOffset}
        />
      </svg>
      <div className="score-gauge-center">
        <span className="score-gauge-main">{mainText}</span>
        {subText && <span className="score-gauge-sub">{subText}</span>}
      </div>
    </div>
  );
}

function ScoreBar({ label, score }: { label: string; score: number }) {
  const isTenScale = score <= 10;
  const max = isTenScale ? 10 : 100;
  const pct = Math.min(100, Math.max(0, isTenScale ? score * 10 : score));

  return (
    <div className="score-bar-row">
      <div className="score-bar-labels">
        <span>{label}</span>
        <strong>
          {score}/{max}
        </strong>
      </div>
      <div className="score-track">
        <div className="score-fill" style={{ width: `${pct}%` }} />
      </div>
    </div>
  );
}

function SpecItem({ label, value }: { label: string; value?: string }) {
  return (
    <div className="spec-item">
      <span className="muted">{label}</span>
      <span>{value || 'Unknown'}</span>
    </div>
  );
}

function CitationsList({ citations }: { citations?: string[] }) {
  if (!citations || citations.length === 0) return null;
  return (
    <div className="card">
      <h4>Sources &amp; Citations</h4>
      <div className="citations-chips">
        {citations.map((url, idx) => (
          <a key={idx} href={url} target="_blank" rel="noreferrer" className="citation-chip">
            <ExternalLink size={12} /> {url}
          </a>
        ))}
      </div>
    </div>
  );
}

function FpsCard({ label, value }: { label: string; value?: string }) {
  const display = value || 'N/A';
  const match = display.match(/(\d+)/);
  const numFps = match ? parseInt(match[1], 10) : 0;

  let tier = 'tier-warn';
  let statusText = 'Demanding';
  let pct = 35;

  if (numFps >= 60) {
    tier = 'tier-smooth';
    statusText = 'Smooth';
    pct = Math.min(100, Math.max(68, numFps));
  } else if (numFps >= 45) {
    tier = 'tier-balanced';
    statusText = 'Playable';
    pct = 58;
  } else if (numFps === 0) {
    pct = 0;
    statusText = 'Unknown';
  }

  return (
    <div className="card fps-card">
      <span className="muted">{label}</span>
      <strong>{display}</strong>
      <div className="fps-track">
        <div className={`fps-fill ${tier}`} style={{ width: `${pct}%` }} />
      </div>
      <span className={`fps-tier ${tier}`}>{statusText}</span>
    </div>
  );
}

function shortRigSummary(specs: PcSpecs): string {
  const model = specs.computerModel || 'PC';
  const gpu = (specs.graphicsCard || '').split(',')[0].replace(/NVIDIA GeForce |Laptop GPU/gi, '').trim();
  const cpu = (specs.processor || '').replace(/12th Gen |13th Gen |14th Gen |Intel\(R\) Core\(TM\) |\(TM\)|\(R\)/gi, '').trim();
  return [model, gpu, cpu].filter(Boolean).join('  |  ');
}
