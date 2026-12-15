import { afterEach, describe, expect, it, vi } from 'vitest';
import { isAlertActive } from '../socModel';
import { PLAYBOOKS, RULES, SCENARIOS, toCharacterResponse, toRuleResponse, CHARACTERS } from './catalog';
import { computeMetrics, searchAlerts } from './engine';
import { seedState } from './seed';
import { demoCtx, demoState, resetDemo, updateDemo } from './store';

const NOW = Date.UTC(2026, 11, 14, 15, 0, 0);

describe('catalogos da demonstracao', () => {
  it('tem os 12 cenarios, 6 personagens, 15 regras e 7 playbooks do backend', () => {
    expect(SCENARIOS).toHaveLength(12);
    expect(CHARACTERS).toHaveLength(6);
    expect(RULES.map((r) => r.id)).toEqual(Array.from({ length: 15 }, (_, i) => `RULE-${String(i + 1).padStart(3, '0')}`));
    expect(PLAYBOOKS).toHaveLength(7);
  });

  it('toda regra aponta para um playbook existente que a cobre', () => {
    for (const rule of RULES) {
      const playbook = PLAYBOOKS.find((p) => p.playbookId === rule.recommendedPlaybook);
      expect(playbook?.applicableRuleIds).toContain(rule.id);
    }
  });

  it('converte para o formato exato dos DTOs', () => {
    expect(Object.keys(toRuleResponse(RULES[0]))).toEqual(['id', 'name', 'description', 'enabled', 'eventTypes', 'severity', 'baseRiskScore', 'mitreTactic', 'mitreTechnique', 'recommendedPlaybook', 'version']);
    expect(toCharacterResponse(CHARACTERS[0])).toEqual({ id: 'ana-beatriz', displayName: 'Ana Beatriz (Analista de SOC)', role: 'SOC_ANALYST', unit: 'synthetic-soc-hq' });
  });
});

describe('historico inicial', () => {
  it('e deterministico e coerente com as maquinas de estado', () => {
    const a = seedState(NOW);
    const b = seedState(NOW);
    expect(a.alerts.map((x) => x.alertId)).toEqual(b.alerts.map((x) => x.alertId));
    const alerts = searchAlerts(a, NOW, { limit: 500 });
    expect(alerts.length).toBeGreaterThanOrEqual(12);
    expect(alerts.some((x) => x.status === 'ESCALATED')).toBe(true);
    expect(alerts.filter((x) => isAlertActive(x.status)).length).toBeGreaterThan(3);
    expect(a.incidents.map((i) => i.status).sort()).toEqual(['CLOSED', 'CLOSED', 'CONTAINED']);
    const metrics = computeMetrics(alerts, a.incidents, NOW);
    expect(metrics.criticalOpenIncidents).toBe(1);
    expect(metrics.mttr.sampleSize).toBe(2);
    expect(metrics.mtta.sampleSize).toBeGreaterThan(5);
    expect(Object.keys(a.vault).every((t) => t.startsWith('tok_'))).toBe(true);
    expect(Object.values(a.vault).every((v) => v.value === '4111111111111111' || v.value.endsWith('@example.com'))).toBe(true);
  });
});

describe('estado persistido da demonstracao', () => {
  afterEach(() => {
    window.sessionStorage.clear();
    vi.restoreAllMocks();
  });

  it('carrega, aplica operacoes, persiste e restaura', () => {
    resetDemo();
    const before = demoState();
    const alert = searchAlerts(before, Date.now(), {}).find((x) => x.status === 'NEW');
    expect(alert).toBeDefined();
    const result = updateDemo((state, ctx) => ({ state: { ...state, alerts: state.alerts.filter((x) => x.alertId !== alert!.alertId) }, removed: ctx.now > 0 }));
    expect(result).toEqual({ removed: true });
    expect(JSON.parse(window.sessionStorage.getItem('coopshield.demo.v1') as string).alerts).toHaveLength(before.alerts.length - 1);
    resetDemo();
    expect(demoState().alerts).toHaveLength(before.alerts.length);
    expect(demoCtx().now).toBeGreaterThan(0);
  });

  it('le o estado salvo numa recarga e ignora dados corrompidos ou sem armazenamento', async () => {
    resetDemo();
    const saved = demoState().alerts.length;
    vi.resetModules();
    const fresh = await import('./store');
    expect(fresh.demoState().alerts).toHaveLength(saved);

    window.sessionStorage.setItem('coopshield.demo.v1', '{corrompido');
    vi.resetModules();
    expect((await import('./store')).demoState().schema).toBe(1);

    window.sessionStorage.setItem('coopshield.demo.v1', JSON.stringify({ schema: 99 }));
    vi.resetModules();
    expect((await import('./store')).demoState().alerts.length).toBeGreaterThan(0);

    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new Error('cota');
    });
    expect(() => fresh.resetDemo()).not.toThrow();
  });
});
