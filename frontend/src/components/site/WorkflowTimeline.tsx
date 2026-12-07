// Ribbed stage timeline for any workflow: friendly labels, expected minutes, current stage highlighted.
import type { StageInfo, TimelineEntry } from '@/services/siteService';
import { fmtTime } from '@/lib/siteUtils';

const HIDE = new Set(['CANCELLED', 'NO_SHOW']);

export default function WorkflowTimeline({
  stages, currentCode, history,
}: { stages: StageInfo[]; currentCode?: string | null; history?: TimelineEntry[] }) {
  const cancelled = currentCode === 'CANCELLED' || currentCode === 'NO_SHOW';
  const shown = stages
    .filter((s) => !HIDE.has(s.code) && (s.code !== 'SUBMITTED' || currentCode === 'SUBMITTED'))
    .sort((a, b) => a.ordinal - b.ordinal);
  const cur = shown.findIndex((s) => s.code === currentCode);
  const idx = cancelled ? -1 : cur < 0 ? 0 : cur;
  const when = (code: string) => history?.find((h) => h.stageCode === code)?.enteredAt;

  if (cancelled) {
    const label = stages.find((s) => s.code === currentCode)?.label ?? 'Cancelled';
    return <p className="rounded-md border border-destructive/60 p-3 text-sm" role="status">{label}</p>;
  }

  return (
    <ol className="relative space-y-5 border-l rule-amber pl-6" aria-label="Progress">
      {shown.map((s, i) => {
        const done = i < idx;
        const now = i === idx;
        const at = when(s.code);
        return (
          <li key={s.code} aria-current={now ? 'step' : undefined} className="relative">
            <span
              aria-hidden="true"
              className="stage-dot absolute -left-[1.95rem] top-1 block h-3.5 w-3.5 rounded-full border-2"
              style={{
                borderColor: 'hsl(var(--primary))',
                background: done || now ? 'hsl(var(--primary))' : 'transparent',
                transform: now ? 'scale(1.35)' : 'scale(1)',
              }}
            />
            <p className={now ? 'font-semibold text-foreground' : done ? 'text-foreground' : 'text-muted-foreground'}>
              {s.label}
              {done && <span className="sr-only"> (done)</span>}
              {now && <span className="sr-only"> (current step)</span>}
            </p>
            <p className="text-xs text-muted-foreground">
              {at ? `Reached ${fmtTime(at)}` : s.targetMinutes && !s.terminal ? `Usually within ${s.targetMinutes >= 120 ? `${Math.round(s.targetMinutes / 60)} h` : `${s.targetMinutes} min`}` : ' '}
            </p>
          </li>
        );
      })}
    </ol>
  );
}
