import { useState } from 'react';
import { ChevronDown, ChevronRight, Wrench, Clock } from 'lucide-react';
import { ToolCallTrace } from '../types';

interface Props {
  traces?: ToolCallTrace[];
  title?: string;
}

export function ToolTraceTimeline({ traces, title = 'Agentic @Tool Execution Trace' }: Props) {
  const [open, setOpen] = useState(false);

  if (!traces || traces.length === 0) return null;

  const totalMs = traces.reduce((acc, t) => acc + t.durationMs, 0);

  return (
    <div className="trace-box">
      <button type="button" className="trace-toggle" onClick={() => setOpen((v) => !v)}>
        <span className="trace-title">
          {open ? <ChevronDown size={16} /> : <ChevronRight size={16} />}
          <Wrench size={15} />
          {title} ({traces.length} call{traces.length > 1 ? 's' : ''})
        </span>
        <span className="trace-meta">
          <Clock size={13} /> {(totalMs / 1000).toFixed(2)}s
        </span>
      </button>

      {open && (
        <div className="trace-list">
          {traces.map((t) => (
            <div key={`${t.step}-${t.toolName}`} className="trace-item">
              <div className="trace-item-head">
                <span className="badge badge-accent">#{t.step}</span>
                <code>{t.toolName}</code>
                <span className="muted">{t.durationMs} ms</span>
              </div>
              <div className="trace-query">Query: {t.query}</div>
              {t.includeDomains && t.includeDomains.length > 0 && (
                <div className="trace-domains">
                  Domains: {t.includeDomains.join(', ')}
                </div>
              )}
              {t.summary && <div className="trace-summary">{t.summary}</div>}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
