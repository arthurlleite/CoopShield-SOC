import { renderHook } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { ApiClient } from './api/client';
import type { Role } from './api/types';
import { resetDemo } from './demo/store';
import { demoGateway, liveGateway, useGateway } from './gateway';

const instant = () => Promise.resolve();
const gatewayAs = (role: Role, username = 'synthetic-soc-manager-01') => demoGateway(() => ({ username, role }), instant);

describe('gateway de demonstracao', () => {
  beforeEach(() => {
    window.sessionStorage.clear();
    resetDemo();
  });

  it('percorre o fluxo do SOC: metricas, alertas, promocao, incidente e playbook', async () => {
    const gw = gatewayAs('SOC_MANAGER');
    expect(gw.mode).toBe('DEMO');
    const metrics = await gw.metrics();
    expect(metrics.activeAlerts).toBeGreaterThan(0);

    const fresh = (await gw.alerts({ status: 'NEW' }))[0];
    expect((await gw.alert(fresh.alertId)).alertId).toBe(fresh.alertId);
    const acked = await gw.transitionAlert(fresh.alertId, 'ACKNOWLEDGED');
    expect(acked.history.at(-1)?.actor).toBe('synthetic-soc-manager-01');
    expect((await gw.assignAlert(fresh.alertId, 'synthetic-soc-analyst-01')).assignee).toBe('synthetic-soc-analyst-01');

    const incident = await gw.createIncident({ alertIds: [fresh.alertId] });
    expect((await gw.incidents()).some((i) => i.incidentId === incident.incidentId)).toBe(true);
    expect((await gw.incident(incident.incidentId)).status).toBe('OPEN');
    await gw.transitionIncident(incident.incidentId, { targetStatus: 'INVESTIGATING' });
    expect((await gw.addNote(incident.incidentId, 'nota')).timeline.at(-1)?.type).toBe('NOTE');
    const [rec] = await gw.recommendations(incident.incidentId);
    const step = rec.steps[0];
    expect((await gw.executeStep(incident.incidentId, rec.playbookId, step.stepId)).playbookExecutions).toHaveLength(1);
  });

  it('laboratorio, deteccao e protecao de dados', async () => {
    const gw = gatewayAs('SOC_MANAGER');
    expect(await gw.scenarios()).toHaveLength(12);
    expect((await gw.characters())[0]).not.toHaveProperty('userId');
    expect(await gw.rules()).toHaveLength(15);
    const run = await gw.startRun({ scenarioId: 'pii-exposed', characterId: 'roberto-nogueira', eventCount: 1 });
    expect((await gw.run(run.runId)).runId).toBe(run.runId);
    await expect(gw.run('nao-existe')).rejects.toMatchObject({ kind: 'not_found' });
    expect(await gw.runEvents(run.correlationId)).toEqual([]);
    expect(Array.isArray(await gw.matches(run.correlationId))).toBe(true);
    expect(Array.isArray(await gw.assessments())).toBe(true);

    expect((await gw.classify({ email: 'a@example.com' })).dataClassification).toBe('SENSITIVE');
    const tokens = await gw.knownTokens();
    expect(tokens.length).toBeGreaterThan(0);
    const granted = await gw.detokenize({ token: tokens[0].token, justification: 'Validar contato no incidente de exposicao.' });
    expect(granted.token).toBe(tokens[0].token);
    await expect(gw.detokenize({ token: tokens[0].token, justification: 'curta' })).rejects.toMatchObject({ kind: 'bad_request' });
    expect((await gw.detokenizations(10))[0].outcome).toBe('DENIED');
  });

  it('aplica a matriz de perfis com 403 generico', async () => {
    const employee = gatewayAs('EMPLOYEE', 'synthetic-employee-01');
    await expect(employee.alerts()).rejects.toMatchObject({ kind: 'forbidden', status: 403 });
    await expect(employee.metrics()).rejects.toMatchObject({ kind: 'forbidden' });
    await expect(employee.detokenize({ token: 'x', justification: 'y' })).rejects.toMatchObject({ kind: 'forbidden' });
    await expect(employee.scenarios()).resolves.toHaveLength(12);
    const analyst = gatewayAs('SOC_ANALYST');
    await expect(analyst.detokenizations()).rejects.toMatchObject({ kind: 'forbidden' });
    const auditor = gatewayAs('AUDITOR');
    await expect(auditor.metrics()).resolves.toHaveProperty('activeAlerts');
    await expect(auditor.incidents()).rejects.toMatchObject({ kind: 'forbidden' });
  });

  it('a latencia padrao simula a rede', async () => {
    vi.useFakeTimers();
    const gw = demoGateway(() => ({ username: 'u', role: 'SOC_MANAGER' }));
    const pending = gw.scenarios();
    await vi.advanceTimersByTimeAsync(400);
    await expect(pending).resolves.toHaveLength(12);
    vi.useRealTimers();
  });
});

describe('gateway ao vivo', () => {
  it('mapeia cada operacao para o endpoint REST do backend', async () => {
    const get = vi.fn(async () => []);
    const post = vi.fn(async () => ({}));
    const put = vi.fn(async () => ({}));
    const gw = liveGateway({ get, post, put } as unknown as ApiClient);
    expect(gw.mode).toBe('LIVE');
    await gw.metrics();
    await gw.alerts({ status: 'NEW', severity: 'HIGH', limit: 5 });
    await gw.alerts();
    await gw.alert('a/1');
    await gw.transitionAlert('a1', 'RESOLVED', 'motivo');
    await gw.transitionAlert('a1', 'ACKNOWLEDGED');
    await gw.assignAlert('a1', 'u');
    await gw.incidents({ status: 'OPEN' });
    await gw.incidents();
    await gw.incident('i1');
    await gw.createIncident({ alertIds: ['a1'] });
    await gw.transitionIncident('i1', { targetStatus: 'CONTAINED' });
    await gw.addNote('i1', 'n');
    await gw.recommendations('i1');
    await gw.executeStep('i1', 'p', 's');
    await gw.rules();
    await gw.matches('c1');
    await gw.matches();
    await gw.assessments('c1');
    await gw.scenarios();
    await gw.characters();
    await gw.startRun({ scenarioId: 's', characterId: 'c' });
    await gw.run('r1');
    await gw.classify({ a: 'b' });
    await gw.detokenize({ token: 't', justification: 'j' });
    await gw.detokenizations();
    expect(await gw.runEvents('c')).toBeNull();
    expect(await gw.knownTokens()).toEqual([]);

    const gets = get.mock.calls.map((c) => (c as unknown as [string])[0]);
    expect(gets).toEqual([
      '/api/v1/soc/metrics',
      '/api/v1/soc/alerts?status=NEW&severity=HIGH&limit=5',
      '/api/v1/soc/alerts',
      '/api/v1/soc/alerts/a%2F1',
      '/api/v1/soc/incidents?status=OPEN',
      '/api/v1/soc/incidents',
      '/api/v1/soc/incidents/i1',
      '/api/v1/soc/incidents/i1/playbook-recommendations',
      '/api/v1/detection/rules',
      '/api/v1/detection/matches?correlationId=c1',
      '/api/v1/detection/matches',
      '/api/v1/risk/assessments?correlationId=c1',
      '/api/v1/simulation/scenarios',
      '/api/v1/simulation/characters',
      '/api/v1/simulation/runs/r1',
      '/api/v1/data-protection/detokenizations?limit=50',
    ]);
    expect(post.mock.calls.map((c) => (c as unknown as [string, unknown])[0])).toEqual([
      '/api/v1/soc/alerts/a1/transitions',
      '/api/v1/soc/alerts/a1/transitions',
      '/api/v1/soc/incidents',
      '/api/v1/soc/incidents/i1/transitions',
      '/api/v1/soc/incidents/i1/notes',
      '/api/v1/soc/incidents/i1/playbook-executions',
      '/api/v1/simulation/runs',
      '/api/v1/data-protection/classify',
      '/api/v1/data-protection/detokenize',
    ]);
    expect((post.mock.calls[1] as unknown as [string, unknown])[1]).toEqual({ targetStatus: 'ACKNOWLEDGED', reason: undefined });
    expect((post.mock.calls[7] as unknown as [string, unknown])[1]).toEqual({ fields: { a: 'b' } });
    expect(put).toHaveBeenCalledWith('/api/v1/soc/alerts/a1/assignee', { assignee: 'u' });
  });
});

describe('useGateway', () => {
  it('usa a demonstracao sem sessao ao vivo e memoriza a instancia', () => {
    const { result, rerender } = renderHook(() => useGateway());
    const first = result.current;
    expect(first.mode).toBe('DEMO');
    rerender();
    expect(result.current).toBe(first);
  });
});
