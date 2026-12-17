import { useEffect, useRef, useState, type CSSProperties, type ReactNode } from 'react';
import { KRI_STATUS, LEVELS, prefersReducedMotion } from '../lib/format';
import type { KriStatus, RiskLevel } from '../lib/report';
import { Icon } from './Icon';

/** Faz o conteudo surgir ao entrar na viewport. */
export function Reveal({ children, delay = 0, className = '' }: { children: ReactNode; delay?: number; className?: string }) {
  const ref = useRef<HTMLDivElement>(null);
  const [visible, setVisible] = useState(false);
  useEffect(() => {
    const el = ref.current;
    if (!el) return;
    const observer = new IntersectionObserver(
      ([entry]) => {
        if (entry.isIntersecting) {
          setVisible(true);
          observer.disconnect();
        }
      },
      { rootMargin: '0px 0px -10% 0px' },
    );
    observer.observe(el);
    return () => observer.disconnect();
  }, []);
  return (
    <div ref={ref} className={`reveal${visible ? ' visible' : ''} ${className}`} style={{ transitionDelay: `${delay}ms` }}>
      {children}
    </div>
  );
}

/** Numero que conta ate o valor quando aparece na tela. */
export function CountUp({ value, decimals = 0, suffix = '' }: { value: number; decimals?: number; suffix?: string }) {
  const ref = useRef<HTMLSpanElement>(null);
  const [shown, setShown] = useState(prefersReducedMotion() ? value : 0);
  useEffect(() => {
    if (prefersReducedMotion()) return;
    const el = ref.current;
    if (!el) return;
    let frame = 0;
    const observer = new IntersectionObserver(([entry]) => {
      if (!entry.isIntersecting) return;
      observer.disconnect();
      const start = performance.now();
      const tick = (now: number) => {
        const t = Math.min(1, (now - start) / 1400);
        const eased = 1 - Math.pow(1 - t, 3);
        setShown(value * eased);
        if (t < 1) frame = requestAnimationFrame(tick);
      };
      frame = requestAnimationFrame(tick);
    });
    observer.observe(el);
    return () => {
      observer.disconnect();
      cancelAnimationFrame(frame);
    };
  }, [value]);
  return (
    <span ref={ref}>
      {shown.toLocaleString('pt-BR', { minimumFractionDigits: decimals, maximumFractionDigits: decimals })}
      {suffix}
    </span>
  );
}

export function LevelBadge({ level, score }: { level: RiskLevel; score?: number }) {
  const meta = LEVELS[level];
  return (
    <span className="level" style={{ '--level-color': meta.color } as CSSProperties}>
      <span className="level-icon" aria-hidden="true">
        <Icon name={meta.icon} />
      </span>
      {meta.label}
      {score !== undefined && <span className="faint">· {score}</span>}
    </span>
  );
}

export function KriBadge({ status }: { status: KriStatus }) {
  const meta = KRI_STATUS[status];
  return (
    <span className="level" style={{ '--level-color': meta.color } as CSSProperties}>
      <span className="level-icon" aria-hidden="true">
        <Icon name={meta.icon} />
      </span>
      {meta.label}
    </span>
  );
}

export function SectionHead({ eyebrow, title, children }: { eyebrow: string; title: ReactNode; children?: ReactNode }) {
  return (
    <Reveal>
      <div style={{ marginBottom: '2.5rem' }}>
        <div className="eyebrow">{eyebrow}</div>
        <h2>{title}</h2>
        {children && <p className="lead">{children}</p>}
      </div>
    </Reveal>
  );
}

