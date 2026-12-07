// /story: only dated facts from public reviews, plus the craft. No invented history.
import { useEffect, useRef, useState } from 'react';
import Reveal from '@/components/site/Reveal';

const BEATS: [string, string, string][] = [
  ['Dec 2024', 'Regulars already talk about our loyalty card', 'Guests described us as a neighbourhood cafe, open late, where you order coffee and talk for hours.'],
  ['Summer 2025', 'Mango ice cream with mango cubes', 'A seasonal favourite that returns every summer, alongside the blueberry cheesecake and iced espresso.'],
  ['2026', 'The Boho room and outdoor seats', 'New guests find the boho interiors, indoors and out, and a corner that doubles as a place to work.'],
  ['Today', 'Open every day till 2 AM', 'Mon to Sat from 8 AM, Sunday from 8:30 AM. Pull up a chair.'],
];

export default function StoryPage() {
  const ref = useRef<HTMLDivElement | null>(null);
  const [fill, setFill] = useState(1);
  useEffect(() => {
    const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
    if (reduce) return;
    setFill(0);
    const el = ref.current;
    if (!el || typeof IntersectionObserver === 'undefined') { setFill(1); return; }
    const io = new IntersectionObserver((e) => { if (e.some((x) => x.isIntersecting)) { setFill(1); io.disconnect(); } }, { threshold: 0.1 });
    io.observe(el);
    return () => io.disconnect();
  }, []);
  return (
    <div className="page page--text">
      <p className="num-label">Our story</p>
      <h1 className="h-display h-section">A lantern left on</h1>
      <p className="mt-4 text-lg">Chochin are the paper lanterns that glow over small streets in Japan to say the kitchen is still open. In Maharashtra, akash kandil do the same thing from a balcony at Diwali. Caffee Delicioso keeps that light on, every night, till 2.</p>
      <div ref={ref} className="relative mt-12 pl-8">
        <span aria-hidden="true" className="timeline-fill absolute left-0 top-0 h-full w-px bg-primary" style={{ transform: `scaleY(${fill})` }} />
        <ol className="space-y-10">
          {BEATS.map(([when, title, body]) => (
            <li key={when}>
              <Reveal>
                <p className="num-label">{when}</p>
                <h2 className="h-display text-2xl">{title}</h2>
                <p className="mt-1 text-muted-foreground">{body}</p>
              </Reveal>
            </li>
          ))}
        </ol>
      </div>
      <section className="mt-14 space-y-8">
        <Reveal><h2 className="h-display text-2xl">The craft: espresso</h2><p className="mt-1 text-muted-foreground">Specialty espressos, hot or iced, pulled to order. The hazelnut mocha is the one regulars ask for by name.</p></Reveal>
        <Reveal><h2 className="h-display text-2xl">The craft: the Korean bun</h2><p className="mt-1 text-muted-foreground">A soft bun with cream cheese, best with an espresso at midnight.</p></Reveal>
      </section>
    </div>
  );
}
