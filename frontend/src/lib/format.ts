import type { CSSProperties } from 'react';
import type { IconName } from './icons';
import type { KriStatus, RiskLevel } from './report';

const TIMEZONE = 'America/Sao_Paulo';

const dateFmt = new Intl.DateTimeFormat('pt-BR', { timeZone: TIMEZONE, day: '2-digit', month: '2-digit', year: 'numeric' });
const timeFmt = new Intl.DateTimeFormat('pt-BR', { timeZone: TIMEZONE, hour: '2-digit', minute: '2-digit', second: '2-digit' });
const shortTimeFmt = new Intl.DateTimeFormat('pt-BR', { timeZone: TIMEZONE, hour: '2-digit', minute: '2-digit' });
const numberFmt = new Intl.NumberFormat('pt-BR');

export const formatDate = (iso: string) => dateFmt.format(new Date(iso));
export const formatTime = (iso: string) => timeFmt.format(new Date(iso));
export const formatShortTime = (iso: string) => shortTimeFmt.format(new Date(iso));
export const formatDateTime = (iso: string) => `${formatDate(iso)} ${formatTime(iso)}`;
export const formatNumber = (value: number) => numberFmt.format(value);

/** Minutos desde a meia-noite no fuso da auditoria (para eixos de 24h). */
export function minutesOfDay(iso: string): number {
  const [h, m, s] = formatTime(iso).split(':').map(Number);
  return h * 60 + m + s / 60;
}

export function formatBytes(bytes: number): string {
  const units = ['B', 'KB', 'MB', 'GB', 'TB'];
  let value = bytes;
  let unit = 0;
  while (value >= 1024 && unit < units.length - 1) {
    value /= 1024;
    unit++;
  }
  return `${value.toLocaleString('pt-BR', { maximumFractionDigits: value >= 100 ? 0 : 2 })} ${units[unit]}`;
}

export interface LevelMeta {
  label: string;
  /** Cor de status (paleta fixa: nunca usada como cor de serie). */
  color: string;
  /** Icone que acompanha a cor: o nivel nunca depende so da cor. */
  icon: IconName;
  sla: string;
}

export const LEVELS: Record<RiskLevel, LevelMeta> = {
  CRITICAL: { label: 'Crítico', color: 'var(--status-critical)', icon: 'octagon-alert', sla: '24 horas' },
  HIGH: { label: 'Alto', color: 'var(--status-serious)', icon: 'triangle-alert', sla: '7 dias' },
  MEDIUM: { label: 'Médio', color: 'var(--status-warning)', icon: 'circle-alert', sla: '30 dias' },
  LOW: { label: 'Baixo', color: 'var(--status-good)', icon: 'info', sla: '90 dias' },
};

export const KRI_STATUS: Record<KriStatus, LevelMeta> = {
  RED: { label: 'Vermelho', color: 'var(--status-critical)', icon: 'circle-x', sla: '' },
  AMBER: { label: 'Âmbar', color: 'var(--status-warning)', icon: 'triangle-alert', sla: '' },
  GREEN: { label: 'Verde', color: 'var(--status-good)', icon: 'circle-check', sla: '' },
};

/** Mesma regua do backend (RiskLevel.fromMatrixScore). */
export function levelFromScore(score: number): RiskLevel {
  if (score >= 20) return 'CRITICAL';
  if (score >= 12) return 'HIGH';
  if (score >= 6) return 'MEDIUM';
  return 'LOW';
}

/** Remove o sufixo em ingles das fases da Kill Chain: "Entrega (Delivery)" -> "Entrega". */
const PHASE_ACCENTS: Record<string, string> = {
  Exploracao: 'Exploração',
  Instalacao: 'Instalação',
  'Acoes no objetivo': 'Ações no objetivo',
};
export const phaseShort = (phase: string) => {
  const short = phase.replace(/\s*\(.*\)$/, '');
  return PHASE_ACCENTS[short] ?? short;
};

export const prefersReducedMotion = () =>
  typeof window !== 'undefined' && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

export function levelStyle(level: RiskLevel): CSSProperties {
  return { '--level-color': LEVELS[level].color } as CSSProperties;
}
