// Local landing pages (late-night, work-friendly, nearby neighbourhoods). Real content, honest about distances.
import { useEffect } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { Button } from '@/components/ui/button';
import NightOwlClock from '@/components/site/NightOwlClock';

interface Landing { h1: string; title: string; intro: string; body: string }
const PAGES: Record<string, Landing> = {
  '/late-night-cafe-baner': {
    h1: 'A late-night cafe in Baner, open till 2 AM',
    title: 'Late-night cafe in Baner, Pune | Caffee Delicioso',
    intro: 'Most cafes in Baner pack up with the brunch crowd. Caffee Delicioso on Pancard Club Road keeps the lights on every day till 2 AM.',
    body: 'Come for a hazelnut mocha at midnight, a Korean cream cheese bun, or a slice of blueberry cheesecake. Sit indoors in the Boho room or outside. Order ahead if you are on your way, and we will have it ready.',
  },
  '/work-friendly-cafe-pancard-club-road': {
    h1: 'A work-friendly cafe on Pancard Club Road',
    title: 'Work-friendly cafe, Pancard Club Road, Baner | Caffee Delicioso',
    intro: 'Guests tell us they come for a coffee and stay for hours, and that it doubles as a co-working space.',
    body: 'Reserve a power-socket desk or the quiet corner for up to 4 hours, then order desk fuel from your seat. We are in Pride Valencia, with indoor and outdoor tables, open till 2 AM.',
  },
  '/cafe-near-balewadi': {
    h1: 'A cafe near Balewadi, open late',
    title: 'Cafe near Balewadi, Pune | Caffee Delicioso',
    intro: 'Coming from Balewadi? We are in Baner on Pancard Club Road, a short drive away.',
    body: 'Open every night till 2 AM, with Korean buns, specialty espresso and a quiet corner for work. Use directions from the Visit page, and book ahead if you are bringing friends.',
  },
  '/cafe-near-aundh': {
    h1: 'A cafe near Aundh for late nights',
    title: 'Cafe near Aundh, Pune | Caffee Delicioso',
    intro: 'Aundh to Baner is a short hop, and worth it after 10 PM when most places have closed.',
    body: 'Find us in Pride Valencia on Pancard Club Road. Hold a table, order ahead for pickup, or plan a team order for the office.',
  },
  '/cafe-near-pimple-nilakh': {
    h1: 'A cafe near Pimple Nilakh, open till 2 AM',
    title: 'Cafe near Pimple Nilakh, Pune | Caffee Delicioso',
    intro: 'Looking for somewhere open late near Pimple Nilakh? We are in Baner, a short drive away.',
    body: 'Espresso, Korean buns and desserts, indoors and outdoors, every night till 2 AM. Order ahead for pickup and skip the wait.',
  },
};

export default function SeoPage() {
  const { pathname } = useLocation();
  const page = PAGES[pathname];
  useEffect(() => {
    if (page) document.title = page.title;
    return () => { document.title = 'Caffee Delicioso | Late-night cafe in Baner, Pune'; };
  }, [page]);
  if (!page) return null;
  return (
    <div className="page page--text">
      <nav aria-label="Breadcrumb" className="mb-4 text-sm text-muted-foreground"><Link to="/" className="underline">Home</Link> / {page.h1}</nav>
      <h1 className="h-display h-section">{page.h1}</h1>
      <p className="mt-4 text-lg">{page.intro}</p>
      <p className="mt-4 text-muted-foreground">{page.body}</p>
      <p className="mt-4 text-muted-foreground">Hours: Mon to Sat 8 AM to 2 AM, Sunday 8:30 AM to 2 AM. Address: Pride Valencia, Pancard Club Road, Baner Gaon, Pune 411069.</p>
      <div className="mt-4"><NightOwlClock /></div>
      <div className="mt-6 flex flex-wrap gap-3">
        <Button asChild><Link to="/book">Hold a table</Link></Button>
        <Button asChild variant="outline"><Link to="/menu">Order ahead</Link></Button>
        <Button asChild variant="ghost"><Link to="/visit">Directions</Link></Button>
      </div>
    </div>
  );
}
