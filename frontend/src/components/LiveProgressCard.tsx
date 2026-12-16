import { useEffect, useState } from 'react';
import { Loader2 } from 'lucide-react';
import { api } from '../api';

interface Props {
  requestId: string | null;
  label: string;
}

export function LiveProgressCard({ requestId, label }: Props) {
  const [elapsedMs, setElapsedMs] = useState(0);
  const [steps, setSteps] = useState<string[]>([]);

  useEffect(() => {
    if (!requestId) return;
    const startedAt = Date.now();
    setElapsedMs(0);
    setSteps([]);

    const timer = setInterval(() => {
      setElapsedMs(Date.now() - startedAt);
    }, 100);

    const poll = () => {
      api
        .getProgress(requestId)
        .then((res) => {
          if (res.steps && res.steps.length > 0) {
            setSteps(res.steps);
          }
        })
        .catch(() => {});
    };

    poll();
    const poller = setInterval(poll, 500);

    return () => {
      clearInterval(timer);
      clearInterval(poller);
    };
  }, [requestId]);

  if (!requestId) return null;

  return (
    <div className="card live-progress-card">
      <div className="live-progress-head">
        <span className="live-status">
          <span className="pulse-dot" />
          <Loader2 size={16} className="spin" />
          <strong>{label}</strong>
        </span>
        <span className="live-timer">{(elapsedMs / 1000).toFixed(1)}s</span>
      </div>

      {steps.length > 0 && (
        <ul className="live-steps">
          {steps.map((step, idx) => (
            <li key={idx} className={idx === steps.length - 1 ? 'current' : ''}>
              {step}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
