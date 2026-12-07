import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { ArrowRight, MapPin, Star } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { useAuth } from '@/context/AuthContext';
import { useLoyaltyMe } from '@/hooks/loyaltyHooks';
import { siteService } from '@/services/siteService';
import NightOwlClock, { useHours } from '@/components/site/NightOwlClock';
import SectionHead from '@/components/site/SectionHead';
import Reveal from '@/components/site/Reveal';
import VegMark from '@/components/site/VegMark';
import HankoStamp from '@/components/site/HankoStamp';
import WaysToEarn from '@/components/site/WaysToEarn';
import { inr, istHour, MAPS_DIRECTIONS, MAPS_PLACE } from '@/lib/siteUtils';

const HISTOGRAM: [number, number][] = [[5, 286], [4, 97], [3, 19], [2, 8], [1, 23]];

function WelcomeStrip() {
  const { isAuthenticated, user } = useAuth();
  if (!isAuthenticated) {
    return (
      <div className="band-surface border-y rule-amber">
        <div className="site-container flex flex-wrap items-center justify-between gap-4 py-5">
          <p className="max-w-2xl">
            Join to collect hanko stamps and reward coins, and keep your bookings and orders in one place. Browsing never needs an account.
          </p>
          <div className="flex gap-3">
            <Button asChild><Link to="/signup">Join us</Link></Button>
            <Button asChild variant="outline"><Link to="/login">Log in</Link></Button>
          </div>
        </div>
      </div>
    );
  }
  return <WelcomeBack name={user?.username ?? ''} />;
}

function WelcomeBack({ name }: { name: string }) {
  const { data: me } = useLoyaltyMe();
  const { data: next } = useQuery({ queryKey: ['site-next-steps'], queryFn: siteService.nextSteps });
  const coins = (me as { coinBalance?: number } | undefined)?.coinBalance;
  let step: { to: string; label: string } = { to: '/menu', label: 'Order ahead' };
  if (next?.upcomingBooking) step = { to: `/track/${next.upcomingBooking.orderId}`, label: 'See your upcoming booking' };
  else if (next?.activeOrders?.[0]) step = { to: `/track/${next.activeOrders[0].orderId}`, label: `Track order ${next.activeOrders[0].orderNumber}` };
  else if (next?.lastOrderAhead) step = { to: '/menu', label: 'Reorder your last order' };
  return (
    <div className="band-surface border-y rule-amber">
      <div className="site-container flex flex-wrap items-center justify-between gap-4 py-5">
        <p>
          Welcome back{name ? `, ${name.split('@')[0]}` : ''}.{' '}
          {coins != null && <strong className="text-primary">{coins} coins</strong>}
          {coins != null && ' in your jar. '}
          <Link to="/account" className="underline">My account</Link>
        </p>
        <Button asChild><Link to={step.to}>{step.label} <ArrowRight className="ml-2 h-4 w-4" aria-hidden="true" /></Link></Button>
      </div>
    </div>
  );
}

export default function HomePage() {
  const { data: hours } = useHours();
  const { data: menu } = useQuery({ queryKey: ['site-menu'], queryFn: siteService.menu });
  const signature = (menu?.categories ?? []).flatMap((c) => c.items).filter((i) => i.signature && i.available).slice(0, 6);
  const bundles = (menu?.categories ?? []).find((c) => c.name.toLowerCase().includes('midnight'))?.items.filter((i) => i.available) ?? [];
  const h = istHour();
  const afterTen = h >= 22 || h < 2;
  const total = HISTOGRAM.reduce((s, [, n]) => s + n, 0);

  return (
    <div>
      {/* Hero */}
      <section className="relative overflow-hidden border-b rule-amber" style={{ background: 'radial-gradient(ellipse at 80% 40%, hsl(25 55% 16%) 0%, hsl(var(--background)) 62%)' }}>
        <div className="site-container grid items-center gap-10 py-12 lg:grid-cols-12 lg:py-20">
          <div className="lg:col-span-7">
            <p className="vert-kicker mb-4 text-sm font-semibold text-primary lg:float-left lg:mr-8 lg:mb-0">
              रात्रीचा कॉफी कट्टा
            </p>
            <h1 className="h-display h-hero vert-title">
              Open till 2.<br />Pull up a chair.
            </h1>
            <p className="mt-6 max-w-xl text-lg text-muted-foreground">
              A Boho corner of Pancard Club Road for long coffees, Korean buns and work that runs late.
            </p>
            <div className="mt-8 flex flex-wrap gap-3">
              <Button asChild size="lg" className="rounded-full px-8"><Link to="/book">Hold a table</Link></Button>
              <Button asChild size="lg" variant="outline" className="rounded-full px-8"><Link to="/menu">Order ahead</Link></Button>
              <Button asChild size="lg" variant="ghost" className="rounded-full px-6"><Link to="/groups">Plan a team order</Link></Button>
            </div>
            <p className="mt-6 flex flex-wrap items-center gap-4 text-sm text-muted-foreground">
              <span className="inline-flex items-center gap-1"><Star className="h-4 w-4 text-primary" aria-hidden="true" /> 4.4 on 433 Google reviews</span>
              <span>Pride Valencia, Pancard Club Road, Baner</span>
            </p>
          </div>
          <div className="lg:col-span-5">
            <div className="lantern" data-open={hours?.open ? 'true' : 'false'} role="img" aria-label="A glowing paper lantern" />
            <div className="mt-6 flex justify-center"><NightOwlClock /></div>
          </div>
        </div>
      </section>

      <WelcomeStrip />

      {/* 01 Who we are */}
      <section className="section">
        <div className="site-container grid gap-10 lg:grid-cols-12">
          <div className="lg:col-span-7">
            <SectionHead n="01" title="Who we are" />
            <Reveal>
              <p className="max-w-2xl text-lg">
                Caffee Delicioso is a neighbourhood cafe on the ground floor of Pride Valencia, on Pancard Club Road in Baner. Boho interiors, seats indoors and out, and a kitchen that keeps going long after the offices have emptied.
              </p>
              <p className="mt-4 max-w-2xl text-muted-foreground">
                Regulars say they come for one coffee and stay for hours. We built the place so that works.
              </p>
            </Reveal>
          </div>
          <Reveal className="lg:col-span-5 lg:mt-16">
            <div className="ribbed rounded-sm border rule-amber p-6">
              <p className="num-label">Hours</p>
              <p className="h-display text-3xl">8 AM to 2 AM</p>
              <p className="mt-2 text-sm text-muted-foreground">Mon to Sat from 8 AM, Sunday from 8:30 AM. Every night, till 2.</p>
            </div>
          </Reveal>
        </div>
      </section>

      {/* 02 What we make */}
      <section className="section band-surface">
        <div className="site-container">
          <SectionHead n="02" title="What we make" kicker="Korean cream cheese buns, espresso and cold coffee, croissants and cheesecake. Order ahead and we will have it ready." />
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3 2xl:grid-cols-6">
            {signature.map((i) => (
              <Reveal key={i.id}>
                <Link to="/menu" className="block h-full rounded-sm border rule-amber p-4 transition-colors hover:bg-secondary">
                  <div className="mb-2 flex items-center justify-between"><VegMark veg={i.veg} /><HankoStamp>Signature</HankoStamp></div>
                  <p className="h-display text-xl">{i.name}</p>
                  <p className="mt-1 text-primary">{inr(i.price)}</p>
                </Link>
              </Reveal>
            ))}
            {signature.length === 0 && <p className="text-muted-foreground">The menu is warming up. <Link to="/menu" className="underline">See the full menu</Link>.</p>}
          </div>
        </div>
      </section>

      {/* 03 Why people return */}
      <section className="section">
        <div className="site-container grid gap-10 lg:grid-cols-12">
          <div className="lg:col-span-7">
            <SectionHead n="03" title="Why people return" />
            <Reveal>
              <ul className="space-y-5 text-lg">
                <li><strong className="text-primary">They stay for hours.</strong> Order a coffee, talk, work. Nobody hurries you.</li>
                <li><strong className="text-primary">We are open late.</strong> Till 2 AM, every day of the week.</li>
                <li><strong className="text-primary">The staff are friendly.</strong> And there is a loyalty card for regulars, now with reward coins.</li>
              </ul>
            </Reveal>
          </div>
          <Reveal className="lg:col-span-5">
            <div className="rounded-sm border rule-amber p-6">
              <p className="h-display text-5xl">4.4<span className="text-xl text-muted-foreground"> / 5</span></p>
              <p className="mb-4 text-sm text-muted-foreground">{total} Google reviews</p>
              <ul className="space-y-2" aria-label="Rating breakdown">
                {HISTOGRAM.map(([stars, n]) => (
                  <li key={stars} className="flex items-center gap-3 text-sm">
                    <span className="w-10">{stars} star</span>
                    <span className="h-2 flex-1 rounded-full bg-secondary"><span className="block h-2 rounded-full bg-primary" style={{ width: `${(n / total) * 100}%` }} /></span>
                    <span className="w-10 text-right text-muted-foreground">{n}</span>
                  </li>
                ))}
              </ul>
              <a href={MAPS_PLACE} target="_blank" rel="noopener noreferrer" className="mt-4 inline-block underline">Read reviews on Google</a>
            </div>
          </Reveal>
        </div>
      </section>

      {/* 04 Three ways to come by */}
      <section className="section band-surface">
        <div className="site-container">
          <SectionHead n="04" title="Three ways to come by" />
          <ol className="divide-y rule-amber border-y rule-amber">
            {[
              ['1', 'Hold a table or a work desk', 'Pick your seat, day and time. Power-socket desks, a quiet corner, a group lounge, outdoor tables.', '/book', 'Hold a table'],
              ['2', 'Order ahead', 'Pickup at the counter or to your table. UPI first, coins welcome.', '/menu', 'Order ahead'],
              ['3', 'Plan a team order', 'Office coffee and snacks, a birthday in the lounge, a study evening. We reply with a plan and price.', '/groups', 'Plan a team order'],
            ].map(([n, t, d, to, cta]) => (
              <li key={n}>
                <Reveal className="grid items-center gap-3 py-6 md:grid-cols-12">
                  <span className="num-label md:col-span-1">0{n}</span>
                  <div className="md:col-span-8"><p className="h-display text-2xl">{t}</p><p className="text-muted-foreground">{d}</p></div>
                  <div className="md:col-span-3 md:text-right"><Button asChild variant="outline"><Link to={to}>{cta}</Link></Button></div>
                </Reveal>
              </li>
            ))}
          </ol>
        </div>
      </section>

      {/* Midnight cravings */}
      <section className="section">
        <div className="site-container">
          <SectionHead title={afterTen ? 'After 10, still cooking' : 'Midnight cravings'} kicker="Ready-made bundles for late nights and long desk afternoons." />
          <div className="grid gap-4 md:grid-cols-2">
            {bundles.map((b) => (
              <Reveal key={b.id}>
                <Link to="/menu" className="flex items-center justify-between gap-4 rounded-sm border rule-amber p-5 hover:bg-secondary">
                  <span className="h-display text-xl">{b.name}</span>
                  <span className="text-primary">{inr(b.price)}</span>
                </Link>
              </Reveal>
            ))}
            {bundles.length === 0 && <p className="text-muted-foreground">Bundles appear here as soon as the menu loads.</p>}
          </div>
        </div>
      </section>

      <section className="section band-surface">
        <div className="site-container"><WaysToEarn /></div>
      </section>

      {/* Visit */}
      <section className="section">
        <div className="site-container flex flex-wrap items-center justify-between gap-6">
          <div>
            <p className="num-label">Find us</p>
            <p className="h-display text-3xl">Ground floor, Pride Valencia</p>
            <p className="text-muted-foreground">Pancard Club Road, Baner Gaon, Pune 411069</p>
          </div>
          <div className="flex flex-wrap gap-3">
            <Button asChild><a href={MAPS_DIRECTIONS} target="_blank" rel="noopener noreferrer"><MapPin className="mr-2 h-4 w-4" aria-hidden="true" />Get directions</a></Button>
            <Button asChild variant="outline"><Link to="/visit">Hours and access</Link></Button>
          </div>
        </div>
      </section>
    </div>
  );
}
