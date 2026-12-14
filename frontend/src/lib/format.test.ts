import { afterEach, describe, expect, it, vi } from 'vitest';
import {
  KRI_STATUS,
  LEVELS,
  formatBytes,
  formatDate,
  formatDateTime,
  formatNumber,
  formatShortTime,
  formatTime,
  levelFromScore,
  levelStyle,
  minutesOfDay,
  phaseShort,
  prefersReducedMotion,
} from './format';

describe('levelFromScore', () => {
  it('usa a mesma regua da matriz 5x5 do backend', () => {
    expect(levelFromScore(25)).toBe('CRITICAL');
    expect(levelFromScore(20)).toBe('CRITICAL');
    expect(levelFromScore(19)).toBe('HIGH');
    expect(levelFromScore(12)).toBe('HIGH');
    expect(levelFromScore(11)).toBe('MEDIUM');
    expect(levelFromScore(6)).toBe('MEDIUM');
    expect(levelFromScore(5)).toBe('LOW');
    expect(levelFromScore(1)).toBe('LOW');
  });
});

describe('metadados de nivel', () => {
  it('nunca depende so da cor: cada nivel e status KRI tem icone e rotulo proprios', () => {
    for (const table of [LEVELS, KRI_STATUS]) {
      const metas = Object.values(table);
      expect(new Set(metas.map((m) => m.icon)).size).toBe(metas.length);
      expect(new Set(metas.map((m) => m.label)).size).toBe(metas.length);
    }
  });

  it('define o SLA de tratamento de cada nivel de risco', () => {
    expect(LEVELS.CRITICAL.sla).toBe('24 horas');
    expect(LEVELS.LOW.sla).toBe('90 dias');
  });

  it('expoe a cor do nivel como variavel CSS', () => {
    expect(levelStyle('HIGH')).toEqual({ '--level-color': 'var(--status-serious)' });
  });
});

describe('formatacao no fuso da auditoria (America/Sao_Paulo)', () => {
  const iso = '2026-12-10T03:06:09Z'; // 00:06:09 em Sao Paulo (UTC-3)

  it('formata data, hora e data-hora', () => {
    expect(formatDate(iso)).toBe('10/12/2026');
    expect(formatTime(iso)).toBe('00:06:09');
    expect(formatShortTime(iso)).toBe('00:06');
    expect(formatDateTime(iso)).toBe('10/12/2026 00:06:09');
  });

  it('converte o instante em minutos desde a meia-noite local', () => {
    expect(minutesOfDay(iso)).toBeCloseTo(6 + 9 / 60, 5);
    expect(minutesOfDay('2026-12-10T02:30:00Z')).toBe(23 * 60 + 30);
  });

  it('agrupa milhares no padrao brasileiro', () => {
    expect(formatNumber(1234567)).toBe('1.234.567');
  });
});

describe('formatBytes', () => {
  it('escolhe a maior unidade com valor >= 1', () => {
    expect(formatBytes(0)).toBe('0 B');
    expect(formatBytes(512)).toBe('512 B');
    expect(formatBytes(1536)).toBe('1,5 KB');
    expect(formatBytes(5 * 1024 ** 3)).toBe('5 GB');
  });

  it('arredonda para inteiro a partir de 100 e para em TB', () => {
    expect(formatBytes(150.4 * 1024 ** 2)).toBe('150 MB');
    expect(formatBytes(2048 * 1024 ** 4)).toBe('2.048 TB');
  });
});

describe('phaseShort', () => {
  it('remove o sufixo em ingles e restaura acentos', () => {
    expect(phaseShort('Entrega (Delivery)')).toBe('Entrega');
    expect(phaseShort('Exploracao (Exploitation)')).toBe('Exploração');
    expect(phaseShort('Acoes no objetivo (Actions on Objectives)')).toBe('Ações no objetivo');
    expect(phaseShort('Reconhecimento')).toBe('Reconhecimento');
  });
});

describe('prefersReducedMotion', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it('respeita a preferencia do sistema', () => {
    const matchMedia = vi.fn((query: string) => ({ matches: query === '(prefers-reduced-motion: reduce)' }));
    vi.stubGlobal('matchMedia', matchMedia);
    expect(prefersReducedMotion()).toBe(true);
    expect(matchMedia).toHaveBeenCalledWith('(prefers-reduced-motion: reduce)');
  });

  it('e falso quando o usuario nao pediu movimento reduzido', () => {
    vi.stubGlobal('matchMedia', () => ({ matches: false }));
    expect(prefersReducedMotion()).toBe(false);
  });
});
