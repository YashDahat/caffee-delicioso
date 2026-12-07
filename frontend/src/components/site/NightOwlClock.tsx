// Live open-status pill ("Open now, until 2 AM"). Server computes past-midnight hours in Asia/Kolkata.
import { useQuery } from '@tanstack/react-query';
import { siteService } from '@/services/siteService';
import { fmtTime } from '@/lib/siteUtils';

export function useHours() {
  return useQuery({ queryKey: ['site-hours'], queryFn: siteService.hours, refetchInterval: 60_000, staleTime: 30_000 });
}

export default function NightOwlClock({ compact = false, className = '' }: { compact?: boolean; className?: string }) {
  const { data } = useHours();
  if (!data) return null;
  const label = data.open
    ? `Open now · until ${fmtTime(data.closesAt) || '2 AM'}`
    : `Closed · opens ${fmtTime(data.nextOpensAt ?? data.opensAt) || 'at 8 AM'}`;
  const short = data.open ? 'Open till 2 AM' : 'Closed now';
  return (
    <span
      role="status"
      className={`inline-flex items-center gap-2 rounded-full border rule-amber px-3 py-1 text-xs font-semibold ${className}`}
      style={{ minHeight: 0 }}
    >
      <span
        aria-hidden="true"
        className="inline-block h-2 w-2 rounded-full"
        style={{ background: data.open ? 'hsl(var(--vermilion))' : 'hsl(var(--muted-foreground))' }}
      />
      <span className={compact ? 'hidden xl:inline' : ''}>{label}</span>
      {compact && <span className="xl:hidden">{short}</span>}
    </span>
  );
}
