import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Button } from '@/components/ui/button';
import { siteService } from '@/services/siteService';
import SectionHead from '@/components/site/SectionHead';
import NightOwlClock from '@/components/site/NightOwlClock';

export default function WorkPage() {
  const { data: free } = useQuery({ queryKey: ['site-free-now'], queryFn: siteService.freeNow, refetchInterval: 60_000 });
  const { data: settings } = useQuery({ queryKey: ['site-settings'], queryFn: siteService.settings });
  const notes: [string, string | undefined][] = [
    ['Wi-Fi', settings?.workWifi], ['Power sockets', settings?.workSockets], ['Quiet hours', settings?.quietHours],
  ];
  const shown = notes.filter(([, v]) => !!v);
  return (
    <div>
      <section className="border-b rule-amber" style={{ background: 'radial-gradient(ellipse at 20% 30%, hsl(25 50% 15%) 0%, hsl(var(--background)) 60%)' }}>
        <div className="site-container py-12 lg:py-20">
          <p className="num-label">Late night and coworking</p>
          <h1 className="h-display h-hero max-w-4xl">Work late, without the office.</h1>
          <p className="mt-5 max-w-2xl text-lg text-muted-foreground">Power-socket desks, a quiet corner and a kitchen that stays open till 2 AM. Reserve a 4-hour work session and your seat is held.</p>
          <div className="mt-6 flex flex-wrap items-center gap-4">
            <Button asChild size="lg" className="rounded-full px-8"><Link to="/book?seat=desk">Book a work desk</Link></Button>
            <NightOwlClock />
          </div>
        </div>
      </section>
      <section className="section">
        <div className="site-container grid gap-10 lg:grid-cols-2">
          <div>
            <SectionHead n="01" title="Desks free right now" />
            {!free ? <p className="text-muted-foreground">Checking…</p> : !free.open ? (
              <p className="text-muted-foreground">We are closed at the moment. Book ahead for when we open.</p>
            ) : (
              <ul className="space-y-3">
                {free.options.filter((o) => o.workFriendly).map((o) => (
                  <li key={o.code} className="flex items-center justify-between rounded-sm border rule-amber p-4">
                    <span className="h-display text-xl">{o.name}</span>
                    <span aria-label={`${o.free} of ${o.capacity} free`}>{o.free} free of {o.capacity}</span>
                  </li>
                ))}
              </ul>
            )}
            <p className="mt-3 text-sm text-muted-foreground">Counted from live bookings, not guessed.</p>
          </div>
          <div>
            <SectionHead n="02" title="Work notes" />
            {shown.length > 0 ? (
              <dl className="space-y-3">{shown.map(([k, v]) => <div key={k} className="flex justify-between border-b rule-amber pb-2"><dt>{k}</dt><dd className="text-muted-foreground">{v}</dd></div>)}</dl>
            ) : (
              <p className="text-muted-foreground">Ask our staff about Wi-Fi and sockets when you arrive. We will list verified details here soon.</p>
            )}
            <p className="mt-6">Fuel: <Link to="/menu" className="underline">Desk fuel, a cappuccino and a croissant</Link>. Order ahead and it lands at your desk.</p>
          </div>
        </div>
      </section>
    </div>
  );
}
