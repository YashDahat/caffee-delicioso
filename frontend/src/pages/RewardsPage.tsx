// /rewards: stamp card, coins, ways to earn, Get started checklist, favourites. Hub linked from My account.
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Check, Circle } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { useAuth } from '@/context/AuthContext';
import { useLoyaltyMe } from '@/hooks/loyaltyHooks';
import { siteService } from '@/services/siteService';
import WaysToEarn from '@/components/site/WaysToEarn';
import SectionHead from '@/components/site/SectionHead';
import { inr } from '@/lib/siteUtils';

function HintChip({ id, children }: { id: string; children: React.ReactNode }) {
  const key = `delicioso-hint-${id}`;
  const [gone, setGone] = useState(() => { try { return localStorage.getItem(key) === '1'; } catch { return false; } });
  if (gone) return null;
  return (
    <div className="mb-6 flex items-center justify-between gap-3 rounded-sm border rule-amber p-3 text-sm">
      <span>{children}</span>
      <Button size="sm" variant="ghost" onClick={() => { try { localStorage.setItem(key, '1'); } catch { /* ignore */ } setGone(true); }}>Dismiss</Button>
    </div>
  );
}

function Signed() {
  const { data: me } = useLoyaltyMe();
  const { data: stamps } = useQuery({ queryKey: ['site-stamps'], queryFn: siteService.stamps });
  const { data: next } = useQuery({ queryKey: ['site-next-steps'], queryFn: siteService.nextSteps });
  const { data: favs } = useQuery({ queryKey: ['site-favs'], queryFn: siteService.favourites });
  const coins = (me as { coinBalance?: number } | undefined)?.coinBalance;
  const per = stamps?.stampsPerCard ?? 10;
  const tried = new Set(next?.triedWorkflows ?? []);
  const items: [string, boolean, string][] = [
    ['Book a table or desk once', tried.has('TABLE_BOOKING'), '/book'],
    ['Order ahead once', tried.has('ORDER_AHEAD'), '/menu'],
    ['Send a team or gathering request (optional)', tried.has('GROUP_REQUEST'), '/groups'],
    ['Share an idea', !!next?.hasSuggested, '/suggest'],
    ['Leave feedback on a finished order', (next?.feedbackPendingOrderIds?.length ?? 1) === 0 && (stamps?.completedVisits ?? 0) > 0, '/orders'],
  ];
  const doneCount = items.filter(([, d]) => d).length;
  return (
    <>
      <HintChip id="rewards">Every finished visit presses one stamp. Fill {per} and you finish a card.</HintChip>
      <div className="grid gap-10 lg:grid-cols-2">
        <section aria-labelledby="stamp-h">
          <h2 id="stamp-h" className="h-display text-2xl">Your stamp card</h2>
          <div className="mt-4 grid grid-cols-5 gap-3" role="img" aria-label={`${stamps?.stampsOnCard ?? 0} of ${per} stamps`}>
            {Array.from({ length: per }).map((_, i) => (
              <span key={i} className="stamp-slot" data-on={i < (stamps?.stampsOnCard ?? 0) ? 'true' : 'false'}>{i < (stamps?.stampsOnCard ?? 0) ? <Check className="h-5 w-5" aria-hidden="true" /> : null}</span>
            ))}
          </div>
          <p className="mt-3 text-muted-foreground">{stamps?.completedVisits ?? 0} visits so far{stamps && stamps.cardsFilled > 0 ? `, ${stamps.cardsFilled} card${stamps.cardsFilled > 1 ? 's' : ''} filled` : ''}.</p>
          <p className="mt-4">Coin balance: <strong className="text-primary">{coins ?? 0}</strong>. Tier and coin history live in <Link to="/account" className="underline">My account</Link>. Use coins at checkout.</p>
        </section>
        <section aria-labelledby="gs-h">
          <h2 id="gs-h" className="h-display text-2xl">Get started ({doneCount}/{items.length})</h2>
          <ul className="mt-4 space-y-2">
            {items.map(([label, done, to]) => (
              <li key={label}>
                <Link to={to} className="flex items-center gap-3 rounded-sm border rule-amber p-3 hover:bg-secondary">
                  {done ? <Check className="h-5 w-5 text-primary" aria-label="Done" /> : <Circle className="h-5 w-5 text-muted-foreground" aria-label="Not yet" />}
                  <span className={done ? 'text-muted-foreground line-through' : ''}>{label}</span>
                </Link>
              </li>
            ))}
          </ul>
        </section>
      </div>
      <section className="mt-12">
        <h2 className="h-display text-2xl">Favourites</h2>
        {favs && favs.length > 0 ? (
          <ul className="mt-3 grid gap-3 sm:grid-cols-2 xl:grid-cols-3">{favs.map((f) => <li key={f.id} className="flex justify-between rounded-sm border rule-amber p-3"><span>{f.item?.name ?? `Item ${f.itemId}`}</span><span className="text-primary">{f.item ? inr(f.item.price) : ''}</span></li>)}</ul>
        ) : <p className="mt-2 text-muted-foreground">Tap the heart on a menu item to keep it here. <Link to="/menu" className="underline">Browse the menu</Link></p>}
      </section>
    </>
  );
}

export default function RewardsPage() {
  const { isAuthenticated } = useAuth();
  return (
    <div className="page">
      <p className="num-label">Rewards</p>
      <h1 className="h-display h-section">Stamps, coins and small thank-yous</h1>
      <div className="mt-8">
        {isAuthenticated ? <Signed /> : (
          <div className="mb-10 rounded-sm border rule-amber p-5">
            <p>Join to collect a hanko stamp for every finished visit and reward coins you can spend at checkout.</p>
            <div className="mt-3 flex gap-3"><Button asChild><Link to="/signup">Join us</Link></Button><Button asChild variant="outline"><Link to="/login?redirect=/rewards">Log in</Link></Button></div>
          </div>
        )}
      </div>
      <div className="mt-12"><SectionHead title="Ways to earn coins" /><WaysToEarn heading={false} /></div>
      <p className="mt-8"><Link to="/support" className="underline">Support</Link></p>
    </div>
  );
}
