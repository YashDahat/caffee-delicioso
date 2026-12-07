// Reduced-motion-aware scroll reveal. Content is visible without JS; JS arms the element, then the observer reveals it.
import { useEffect, useRef, useState, type ReactNode, type ElementType } from 'react';

export default function Reveal({ children, className = '', as: Tag = 'div' }: { children: ReactNode; className?: string; as?: ElementType }) {
  const ref = useRef<HTMLElement | null>(null);
  const [armed, setArmed] = useState(false);
  const [shown, setShown] = useState(false);

  useEffect(() => {
    const el = ref.current;
    if (!el) return;
    const reduce = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
    if (reduce || typeof IntersectionObserver === 'undefined') return;
    setArmed(true);
    const io = new IntersectionObserver(
      (entries) => {
        if (entries.some((e) => e.isIntersecting)) {
          setShown(true);
          io.disconnect();
        }
      },
      { threshold: 0.15 },
    );
    io.observe(el);
    return () => io.disconnect();
  }, []);

  return (
    <Tag ref={ref} data-armed={armed ? 'true' : 'false'} className={`reveal ${shown ? 'is-in' : ''} ${className}`}>
      {children}
    </Tag>
  );
}
