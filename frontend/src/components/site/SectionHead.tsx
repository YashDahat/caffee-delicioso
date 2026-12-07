import type { ReactNode } from 'react';
import Reveal from '@/components/site/Reveal';

export default function SectionHead({ n, title, kicker }: { n?: string; title: ReactNode; kicker?: ReactNode }) {
  return (
    <Reveal className="mb-8 border-t rule-amber pt-4">
      {n && <span className="num-label">{n}</span>}
      <h2 className="h-display h-section mt-1">
        <span className="brush-underline">{title}</span>
      </h2>
      {kicker && <p className="mt-4 max-w-2xl text-muted-foreground">{kicker}</p>}
    </Reveal>
  );
}
