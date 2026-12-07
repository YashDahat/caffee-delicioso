// "Ways to earn": live from the loyalty rules endpoint, never hard-coded numbers.
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { siteService } from '@/services/siteService';
import HankoStamp from '@/components/site/HankoStamp';
import SectionHead from '@/components/site/SectionHead';

export function useEarnRules() {
  return useQuery({ queryKey: ['site-earn-rules'], queryFn: siteService.earnRules, staleTime: 5 * 60_000 });
}

export default function WaysToEarn({ heading = true }: { heading?: boolean }) {
  const { data } = useEarnRules();
  const rules = (data ?? []).filter((r) => r.coins > 0);
  return (
    <div>
      {heading && <SectionHead title="Ways to earn coins" kicker="Coins are for taking part, never for a good rating. Spend them at checkout." />}
      {rules.length === 0 ? (
        <p className="text-muted-foreground">Earning rules load here shortly.</p>
      ) : (
        <ul className="grid gap-3 sm:grid-cols-2 xl:grid-cols-3">
          {rules.map((r) => (
            <li key={r.eventType} className="flex items-center justify-between gap-3 rounded-sm border rule-amber p-4">
              <span>{r.label}</span>
              <HankoStamp>+{r.coins}</HankoStamp>
            </li>
          ))}
        </ul>
      )}
      <p className="mt-4 text-sm text-muted-foreground">Reviews and feedback are rewarded for submitting, whatever the rating. <Link to="/loyalty-terms" className="underline">Loyalty terms</Link></p>
    </div>
  );
}
