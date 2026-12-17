import { describe, expect, it } from 'vitest';
import { ALERT_STATUSES, INCIDENT_STATUSES, RESPONSE_PHASES, ROLES } from './api/types';
import {
  ALERT_STATUS_META,
  CLASSIFICATION_LEVEL_META,
  DATA_TYPE_LABEL,
  DENIAL_LABEL,
  formatDuration,
  INCIDENT_STATUS_META,
  PHASE_LABEL,
  ROLE_LABEL,
  ROLE_PERSONA,
  scoreHistogram,
  shortId,
  techniqueId,
  topCounts,
} from './socFormat';

describe('rotulos', () => {
  it('cobrem todos os valores dos enums', () => {
    ROLES.forEach((r) => expect(ROLE_LABEL[r] && ROLE_PERSONA[r]).toBeTruthy());
    ALERT_STATUSES.forEach((s) => expect(ALERT_STATUS_META[s].icon).toBeTruthy());
    INCIDENT_STATUSES.forEach((s) => expect(INCIDENT_STATUS_META[s].verb).toBeTruthy());
    RESPONSE_PHASES.forEach((p) => expect(PHASE_LABEL[p]).toBeTruthy());
    expect(Object.keys(DATA_TYPE_LABEL)).toHaveLength(10);
    expect(Object.keys(DENIAL_LABEL)).toHaveLength(7);
    expect(CLASSIFICATION_LEVEL_META.RESTRICTED.icon).toBe('shield-alert');
  });
});

describe('formatDuration', () => {
  it.each([
    [null, '—'],
    [undefined, '—'],
    [-5, '0 s'],
    [0, '0 s'],
    [45, '45 s'],
    [60, '1 min'],
    [200, '3 min 20 s'],
    [3600, '1 h 00 min'],
    [7500, '2 h 05 min'],
    [86400, '1 d'],
    [97200, '1 d 3 h'],
  ])('%s -> %s', (value, expected) => {
    expect(formatDuration(value)).toBe(expected);
  });
});

describe('auxiliares', () => {
  it('encurta ids longos', () => {
    expect(shortId('3f2a9c1e-0000-4000-8000-000000000000')).toBe('3f2a9c1e…');
    expect(shortId('RULE-001')).toBe('RULE-001');
  });

  it('conta e ordena (empate pela chave)', () => {
    const items = ['b', 'a', 'b', 'c', 'a', 'b'];
    expect(topCounts(items, (x) => x, 2)).toEqual([
      { key: 'b', value: 3 },
      { key: 'a', value: 2 },
    ]);
    expect(topCounts(['z', 'y'], (x) => x)).toEqual([
      { key: 'y', value: 1 },
      { key: 'z', value: 1 },
    ]);
  });

  it('distribui pontuacoes em 10 faixas (100 na ultima)', () => {
    const bins = scoreHistogram([0, 9, 10, 55, 99, 100, -3, 120]);
    expect(bins).toHaveLength(10);
    expect(bins[0].count).toBe(3);
    expect(bins[1].count).toBe(1);
    expect(bins[5].count).toBe(1);
    expect(bins[9]).toEqual({ from: 90, to: 100, count: 3 });
  });

  it('extrai o id da tecnica MITRE', () => {
    expect(techniqueId('T1110 - Brute Force')).toBe('T1110');
  });
});
