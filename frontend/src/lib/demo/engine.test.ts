import { describe, expect, it } from 'vitest';
import { ApiError, UUID_RE } from '../api/client';
import type { AlertResponse } from '../api/types';
import { demoToken, tokenType } from '../dataProtection';
import { RULES, SCENARIOS, type RuleDefinition } from './catalog';
import {
  addIncidentNote,
  aggregateDurations,
  assignAlert,
  classify,
  computeMetrics,
  createIncident,
  demoError,
  detokenize,
  emptyState,
  evaluateRule,
  executePlaybookStep,
  findAlert,
  findIncident,
  generateScenarioEvents,
  incidentRecommendations,
  listDetokenizations,
  mulberry32,
  parseIsoDuration,
  recommendPlaybooks,
  riskFactors,
  riskScore,
  runEvents,
  searchAlerts,
  searchIncidents,
  simulatedOutcome,
  simulateRun,
  transitionAlert,
  transitionIncident,
  uuid,
  viewRun,
  visibleAssessments,
  visibleMatches,
  type Ctx,
  type DemoEvent,
  type DemoState,
} from './engine';

const T0 = Date.UTC(2026, 11, 14, 12, 0, 0);
const ctxAt = (now: number, seed = 1): Ctx => ({ now, random: mulberry32(seed) });
const LATER = T0 + 60_000;

/** Espera o erro tipado com a categoria e o codigo do backend. */
function expectApiError(fn: () => unknown, kind: string, code?: string) {
  try {
    fn();
  } catch (error) {
    expect(error).toBeInstanceOf(ApiError);
    expect((error as ApiError).kind).toBe(kind);
    if (code) expect((error as ApiError).code).toBe(code);
    return error as ApiError;
  }
  throw new Error('esperava ApiError');
}

function run(scenarioId: string, characterId = 'fernanda-lima', eventCount?: number, state = emptyState(), now = T0) {
  return simulateRun(state, { scenarioId, characterId, eventCount }, ctxAt(now, eventCount ?? 7));
}

function stateWithAlerts() {
  const { state, run: r } = run('account-compromised', 'fernanda-lima', 6);
  const alerts = state.alerts.filter((a) => a.correlationId === r.correlationId);
  return { state, run: r, alerts };
}

function ack(state: DemoState, alertId: string, now = LATER) {
  return transitionAlert(state, alertId, 'ACKNOWLEDGED', undefined, 'analista', ctxAt(now)).state;
}

describe('contexto deterministico', () => {
  it('mulberry32 repete a sequencia para a mesma semente', () => {
    const a = mulberry32(42);
    const b = mulberry32(42);
    expect([a(), a()]).toEqual([b(), b()]);
    expect(uuid(ctxAt(T0))).toMatch(UUID_RE);
  });

  it('demoError imita o formato de erro da API', () => {
    const error = demoError(ctxAt(T0), 'conflict', 409, 'illegal_transition', 'msg', 'req');
    expect([error.kind, error.status, error.code, error.detail, error.requestId]).toEqual(['conflict', 409, 'illegal_transition', 'msg', 'req']);
    expect(demoError(ctxAt(T0), 'not_found', 404).code).toBeNull();
  });
});

describe('simulador (Scenario.java)', () => {
  it.each(SCENARIOS.map((s) => [s.id, s.defaultEventCount]))('%s gera a quantidade pedida', (id, count) => {
    const events = generateScenarioEvents(id, count, ctxAt(T0));
    expect(events).toHaveLength(count);
    events.forEach((e) => expect(e.sourceIp).toMatch(/^(203\.0\.113|198\.51\.100|192\.0\.2)\.\d+$/));
  });

  it('respeita os limites de cada roteiro', () => {
    expect(generateScenarioEvents('normal', 1, ctxAt(T0)).map((e) => e.eventType)).toEqual(['authentication.login.success']);
    expect(generateScenarioEvents('normal', 3, ctxAt(T0)).at(-1)?.eventType).toBe('authentication.logout');
    expect(generateScenarioEvents('account-compromised', 2, ctxAt(T0)).map((e) => e.eventType)).toEqual(['authentication.login.failure', 'device.unrecognized']);
    expect(generateScenarioEvents('unknown-device', 1, ctxAt(T0))[0].eventType).toBe('device.unrecognized');
    expect(generateScenarioEvents('failures-then-success', 1, ctxAt(T0))).toHaveLength(1);
    expect(generateScenarioEvents('api-anomaly', 2, ctxAt(T0)).map((e) => e.metadata.httpStatus)).toEqual(['401', '403']);
    expect(generateScenarioEvents('admin-change', 4, ctxAt(T0)).map((e) => e.eventType)[3]).toBe('admin.permission.changed');
    expect(generateScenarioEvents('desconhecido', 3, ctxAt(T0))).toEqual([]);
  });

  it('pii-exposed usa so valores sinteticos: example.com e o cartao de teste, nunca CPF', () => {
    const [event] = generateScenarioEvents('pii-exposed', 1, ctxAt(T0));
    expect(event.metadata.customerEmail).toMatch(/^cliente\.[0-9a-f]{8}@example\.com$/);
    expect(event.metadata.cardNumber).toBe('4111111111111111');
    expect(Object.keys(event.metadata)).not.toContain('cpf');
  });
});

describe('motor de deteccao', () => {
  const rule = (id: string) => RULES.find((r) => r.id === id) as RuleDefinition;
  const ev = (over: Partial<DemoEvent>): DemoEvent => ({
    eventId: over.eventId ?? 'e',
    eventType: 'x',
    action: 'A',
    outcome: 'SUCCESS',
    targetResourceType: 't',
    targetResourceId: 'r',
    deviceId: 'd1',
    deviceKnown: true,
    sourceIp: '192.0.2.1',
    geo: 'synthetic-region',
    metadata: {},
    actorUserId: 'u1',
    actorRole: 'EMPLOYEE',
    correlationId: 'c',
    occurredAt: new Date(T0).toISOString(),
    revealAt: T0,
    ...over,
  });

  it('converte janelas ISO-8601', () => {
    expect(parseIsoDuration('PT10M')).toBe(600_000);
    expect(parseIsoDuration('PT1H30S')).toBe(3_630_000);
    expect(parseIsoDuration('P1D')).toBe(0);
  });

  it('threshold-count conta historico + evento (com filtro de metadado)', () => {
    const r = rule('RULE-011');
    const history = [1, 2, 3].map((i) => ev({ eventId: `h${i}`, eventType: 'api.response.error', metadata: { httpStatus: '401' } }));
    expect(evaluateRule(r, ev({ eventType: 'api.response.error', metadata: { httpStatus: '401' } }), history)?.observedValue).toBe(4);
    expect(evaluateRule(r, ev({ eventType: 'api.response.error', metadata: { httpStatus: '403' } }), history)).toBeNull();
    expect(evaluateRule(rule('RULE-014'), ev({ eventType: 'admin.account.created' }), [ev({ eventId: 'h', eventType: 'admin.permission.changed' })])?.observedValue).toBe(2);
  });

  it('single-event-flag aplica metadado, dispositivo e perfis privilegiados', () => {
    expect(evaluateRule(rule('RULE-003'), ev({ eventType: 'device.unrecognized' }), [])).toMatchObject({ observedValue: 1, threshold: 1 });
    const r13 = rule('RULE-013');
    expect(evaluateRule(r13, ev({ eventType: 'data.access.export', metadata: { outOfPattern: 'true' }, actorRole: 'IT_ADMIN' }), [])).not.toBeNull();
    expect(evaluateRule(r13, ev({ eventType: 'data.access.export', metadata: { outOfPattern: 'true' }, actorRole: 'EMPLOYEE' }), [])).toBeNull();
    expect(evaluateRule(r13, ev({ eventType: 'data.access.export', metadata: {} }), [])).toBeNull();
    const knownOnly = { ...rule('RULE-003'), conditions: { deviceKnownEquals: 'false' } };
    expect(evaluateRule(knownOnly, ev({ deviceKnown: true }), [])).toBeNull();
    expect(evaluateRule(knownOnly, ev({ deviceKnown: false }), [])).not.toBeNull();
  });

  it('failure-then-success exige o sucesso e falhas suficientes', () => {
    const r = rule('RULE-001');
    const failures = [1, 2, 3, 4].map((i) => ev({ eventId: `f${i}`, eventType: 'authentication.login.failure' }));
    expect(evaluateRule(r, ev({ eventType: 'authentication.login.success' }), failures)?.evidenceEventIds).toHaveLength(5);
    expect(evaluateRule(r, ev({ eventType: 'authentication.login.success' }), failures.slice(1))).toBeNull();
    expect(evaluateRule(r, ev({ eventType: 'authentication.login.failure' }), failures)).toBeNull();
  });

  it('atypical-hour usa o indicador sintetico hourOfDay', () => {
    const r = rule('RULE-002');
    expect(evaluateRule(r, ev({ metadata: { hourOfDay: '03' } }), [])?.observedValue).toBe(3);
    expect(evaluateRule(r, ev({ metadata: { hourOfDay: '10' } }), [])).toBeNull();
    expect(evaluateRule(r, ev({}), [])).toBeNull();
  });

  it('impossible-travel compara a regiao do login anterior', () => {
    const r = rule('RULE-004');
    const prev = ev({ eventId: 'p', eventType: 'authentication.login.success', geo: 'synthetic-region' });
    expect(evaluateRule(r, ev({ eventType: 'authentication.login.success', geo: 'synthetic-unusual-region' }), [prev])?.evidenceEventIds).toEqual(['p', 'e']);
    expect(evaluateRule(r, ev({ eventType: 'authentication.login.success' }), [prev])).toBeNull();
    expect(evaluateRule(r, ev({ eventType: 'authentication.login.success' }), [])).toBeNull();
  });

  it('sequence-two-types e same-device-multiple-accounts', () => {
    const r9 = rule('RULE-009');
    expect(evaluateRule(r9, ev({ eventType: 'data.access.query' }), [ev({ eventId: 'a', eventType: 'admin.account.created' })])).not.toBeNull();
    expect(evaluateRule(r9, ev({ eventType: 'data.access.query' }), [])).toBeNull();
    const r15 = rule('RULE-015');
    const others = ['u2', 'u3'].map((u) => ev({ eventId: u, actorUserId: u, eventType: 'authentication.login.failure' }));
    expect(evaluateRule(r15, ev({ eventType: 'authentication.login.success' }), others)?.observedValue).toBe(3);
    expect(evaluateRule(r15, ev({ eventType: 'authentication.login.success' }), others.slice(1))).toBeNull();
    expect(evaluateRule({ ...r15, evaluatorType: 'desconhecido' }, ev({}), [])).toBeNull();
  });

  it('dispositivo compartilhado entre personagens aciona a regra por dispositivo', () => {
    let state = emptyState();
    for (const [i, characterId] of ['fernanda-lima', 'roberto-nogueira', 'marina-souza'].entries()) {
      const generated = run('normal', characterId, 1, state, T0 + i * 1000).state;
      state = generated;
    }
    // Forca o mesmo dispositivo nos tres logins e reavalia: o historico por dispositivo junta atores diferentes.
    const events = state.events.map((e) => ({ ...e, deviceId: 'synthetic-device-shared' }));
    const last = events.at(-1) as DemoEvent;
    expect(evaluateRule(RULES.find((r) => r.id === 'RULE-015') as RuleDefinition, last, events.slice(0, -1))?.observedValue).toBe(3);
  });
});

describe('motor de risco (RiskScoreCalculator)', () => {
  it('soma os quatro fatores com limites', () => {
    const factors = riskFactors('HIGH', 'Credential Access', 6, 4, 1);
    expect(factors.map((f) => f.points)).toEqual([45, 12, 6, 5]);
    expect(riskScore(factors)).toBe(68);
    expect(riskFactors('CRITICAL', 'Exfiltration', 99, 1, 9).map((f) => f.points)).toEqual([70, 15, 15, 15]);
    expect(riskScore(riskFactors('CRITICAL', 'Exfiltration', 99, 1, 9))).toBe(100);
    expect(riskFactors('BOGUS', 'Outra', 1, 0, 0).map((f) => f.points)).toEqual([0, 5, 0, 0]);
    expect(riskScore([{ name: 'X', points: -10, detail: '' }])).toBe(0);
  });
});

describe('laboratorio: execucao completa', () => {
  it('valida cenario, personagem e quantidade como a API', () => {
    expectApiError(() => run('nada'), 'bad_request', 'invalid_simulation_request');
    expectApiError(() => run('normal', 'ninguem'), 'bad_request', 'invalid_simulation_request');
    expectApiError(() => run('normal', 'fernanda-lima', 0), 'bad_request');
    expectApiError(() => run('normal', 'fernanda-lima', 101), 'bad_request');
    expectApiError(() => run('normal', 'fernanda-lima', 2.5), 'bad_request');
  });

  it('conta comprometida: eventos -> deteccoes -> risco -> alertas, revelados com o tempo', () => {
    const { state, run: r, alerts } = stateWithAlerts();
    expect(r.requestedEventCount).toBe(6);
    expect(alerts.map((a) => a.ruleId).sort()).toEqual(['RULE-001', 'RULE-003']);
    expect(alerts.every((a) => a.status === 'NEW' && a.allowedTransitions.join() === 'ACKNOWLEDGED')).toBe(true);
    expect(viewRun(state.runs[0], state.events, T0).status).toBe('RUNNING');
    expect(viewRun(state.runs[0], state.events, T0).publishedEventCount).toBe(0);
    const done = viewRun(state.runs[0], state.events, LATER);
    expect([done.status, done.publishedEventCount, done.completedAt !== null]).toEqual(['COMPLETED', 6, true]);
    expect(runEvents(state, r.correlationId, LATER)).toHaveLength(6);
    expect(visibleMatches(state, T0)).toHaveLength(0);
    expect(visibleMatches(state, LATER, r.correlationId)).toHaveLength(2);
    expect(visibleMatches(state, LATER, 'outro')).toHaveLength(0);
    expect(visibleAssessments(state, LATER)).toHaveLength(2);
    expect(visibleAssessments(state, LATER, r.correlationId)[0].factors).toHaveLength(4);
    expect(viewRun({ ...state.runs[0], completedAt: null }, state.events, LATER).status).toBe('RUNNING');
  });

  it('tokeniza os campos sensiveis antes de guardar o evento', () => {
    const { state } = run('pii-exposed', 'roberto-nogueira', 1);
    const [event] = state.events;
    expect(tokenType(event.metadata.customerEmail)).toBe('EMAIL');
    expect(tokenType(event.metadata.cardNumber)).toBe('PAYMENT_CARD');
    expect(event.metadata.fieldType).toBe('synthetic-customer-id');
    expect(state.vault[event.metadata.cardNumber]).toEqual({ type: 'PAYMENT_CARD', value: '4111111111111111' });
  });

  it('recorrencia do ator eleva o risco da segunda deteccao', () => {
    const { state } = run('pii-exposed', 'roberto-nogueira', 2);
    const scores = state.assessments.map((a) => a.score);
    expect(scores[1]).toBeGreaterThan(scores[0]);
  });
});

describe('alertas', () => {
  it('busca com filtros, ordem e limite', () => {
    const { state } = stateWithAlerts();
    expect(searchAlerts(state, LATER, {})).toHaveLength(2);
    expect(searchAlerts(state, LATER, { severity: 'HIGH' }).map((a) => a.ruleId)).toEqual(['RULE-001']);
    expect(searchAlerts(state, LATER, { status: 'RESOLVED' })).toHaveLength(0);
    expect(searchAlerts(state, LATER, { limit: 1 })).toHaveLength(1);
    expect(searchAlerts(state, T0, {})).toHaveLength(0);
  });

  it('detalhe e 404', () => {
    const { state, alerts } = stateWithAlerts();
    expect(findAlert(state, LATER, alerts[0].alertId, ctxAt(LATER)).alertId).toBe(alerts[0].alertId);
    expectApiError(() => findAlert(state, LATER, 'x', ctxAt(LATER)), 'not_found');
  });

  it('transicoes: 404, 400, 409 e sucesso com historico e tempos', () => {
    const { state, alerts } = stateWithAlerts();
    const id = alerts[0].alertId;
    const ctx = ctxAt(LATER);
    expectApiError(() => transitionAlert(state, 'nao-existe', 'ACKNOWLEDGED', undefined, 'a', ctx), 'not_found');
    expectApiError(() => transitionAlert(state, id, 'BOGUS' as never, undefined, 'a', ctx), 'bad_request', 'invalid_request');
    expectApiError(() => transitionAlert(state, id, 'ACKNOWLEDGED', 'x'.repeat(1001), 'a', ctx), 'bad_request');
    expectApiError(() => transitionAlert(state, id, 'RESOLVED', 'motivo', 'a', ctx), 'conflict', 'illegal_transition');

    const acked = transitionAlert(state, id, 'ACKNOWLEDGED', '  ', 'analista', ctx);
    expect(acked.alert.acknowledgedAt).toBe(new Date(LATER).toISOString());
    expect(acked.alert.history[0]).toMatchObject({ fromStatus: 'NEW', toStatus: 'ACKNOWLEDGED', reason: null, actor: 'analista' });
    expect(acked.alert.allowedTransitions).toEqual(['IN_TRIAGE', 'FALSE_POSITIVE']);

    expectApiError(() => transitionAlert(acked.state, id, 'FALSE_POSITIVE', '', 'a', ctx), 'bad_request');
    const fp = transitionAlert(acked.state, id, 'FALSE_POSITIVE', ' rotina conhecida ', 'a', ctxAt(LATER + 1000));
    expect([fp.alert.status, fp.alert.resolvedAt !== null, fp.alert.history[1].reason]).toEqual(['FALSE_POSITIVE', true, 'rotina conhecida']);
    const reopened = transitionAlert(fp.state, id, 'IN_TRIAGE', 'nova evidencia', 'a', ctxAt(LATER + 2000));
    expect([reopened.alert.resolvedAt, reopened.alert.acknowledgedAt]).toEqual([null, acked.alert.acknowledgedAt]);
  });

  it('atribuicao so com usuario valido e alerta ativo', () => {
    const { state, alerts } = stateWithAlerts();
    const id = alerts[0].alertId;
    const ctx = ctxAt(LATER);
    expectApiError(() => assignAlert(state, 'x', 'synthetic-soc-analyst-01', ctx), 'not_found');
    expectApiError(() => assignAlert(state, id, 'a b', ctx), 'bad_request');
    expect(assignAlert(state, id, 'synthetic-soc-analyst-01', ctx).alert.assignee).toBe('synthetic-soc-analyst-01');
    let s = ack(state, id);
    s = transitionAlert(s, id, 'FALSE_POSITIVE', 'motivo', 'a', ctx).state;
    expectApiError(() => assignAlert(s, id, 'synthetic-soc-analyst-01', ctx), 'conflict');
  });
});

describe('incidentes', () => {
  function promoted() {
    const { state, alerts } = stateWithAlerts();
    let s = state;
    alerts.forEach((a) => (s = ack(s, a.alertId)));
    const created = createIncident(s, { alertIds: alerts.map((a) => a.alertId), assignee: 'synthetic-soc-analyst-01' }, 'analista', ctxAt(LATER + 5000));
    return { ...created, alerts };
  }

  it('recomenda playbooks por cobertura, indicacoes e id', () => {
    const recs = recommendPlaybooks(['RULE-001', 'RULE-003', 'RULE-001'], ['playbook-conta-possivelmente-comprometida']);
    expect(recs[0].playbook.playbookId).toBe('playbook-conta-possivelmente-comprometida');
    expect(recs[0].rationale).toContain('Cobre 1 regra(s) acionada(s): RULE-001');
    expect(recommendPlaybooks([], ['playbook-ameaca-interna'])[0].rationale).toContain('Não cobre diretamente');
    expect(recommendPlaybooks([], [])).toEqual([]);
  });

  it('valida a promocao', () => {
    const { state, alerts } = stateWithAlerts();
    const ctx = ctxAt(LATER);
    const ids = alerts.map((a) => a.alertId);
    expectApiError(() => createIncident(state, { alertIds: [] }, 'a', ctx), 'bad_request');
    expectApiError(() => createIncident(state, { alertIds: ['nao-uuid'] }, 'a', ctx), 'bad_request');
    expectApiError(() => createIncident(state, { alertIds: ids, title: 'x'.repeat(201) }, 'a', ctx), 'bad_request');
    expectApiError(() => createIncident(state, { alertIds: ids, assignee: 'x y' }, 'a', ctx), 'bad_request');
    expectApiError(() => createIncident(state, { alertIds: ['00000000-0000-4000-8000-000000000000'] }, 'a', ctx), 'not_found');
    expectApiError(() => createIncident(state, { alertIds: ids }, 'a', ctx), 'conflict', 'illegal_transition');
  });

  it('promove: severidade maxima, evidencias, linha do tempo e alertas escalados', () => {
    const { state, incident, alerts } = promoted();
    expect(incident.severity).toBe('HIGH');
    expect(incident.title).toBe('Incidente: Múltiplas falhas de login seguidas de sucesso');
    expect(incident.recommendedPlaybookId).toBe('playbook-conta-possivelmente-comprometida');
    expect(incident.timeline.map((t) => t.type)).toEqual(['CREATED', 'ASSIGNED']);
    expect(incident.evidence.filter((e) => e.type === 'ALERT')).toHaveLength(2);
    expect(incident.allowedTransitions).toEqual(['INVESTIGATING']);
    const escalated = state.alerts.filter((a) => alerts.some((x) => x.alertId === a.alertId));
    expect(escalated.every((a) => a.status === 'ESCALATED' && a.incidentId === incident.incidentId && a.allowedTransitions.length === 0)).toBe(true);
    expect(searchIncidents(state, {})).toHaveLength(1);
    expect(searchIncidents(state, { status: 'CLOSED' })).toHaveLength(0);
    expect(searchIncidents(state, { severity: 'HIGH', limit: 0 })).toHaveLength(1);
    expect(findIncident(state, incident.incidentId, ctxAt(LATER)).incidentId).toBe(incident.incidentId);
    expectApiError(() => findIncident(state, 'x', ctxAt(LATER)), 'not_found');
  });

  it('titulo informado e sem playbook quando nenhuma regra e coberta', () => {
    const { state, alerts } = stateWithAlerts();
    const s = ack(state, alerts[0].alertId);
    const bare = { ...s, alerts: s.alerts.map((a) => ({ ...a, ruleId: 'RULE-999', recommendedPlaybookId: null })) };
    const { incident } = createIncident(bare, { alertIds: [alerts[0].alertId], title: '  Meu titulo ' }, 'a', ctxAt(LATER));
    expect([incident.title, incident.recommendedPlaybookId, incident.assignee]).toEqual(['Meu titulo', null, null]);
    expect(incident.timeline[0].message).not.toContain('Playbook recomendado');
  });

  it('ciclo completo: regras de encerramento, perfil, contencao e resolucao dos alertas', () => {
    const { state, incident } = promoted();
    const id = incident.incidentId;
    const move = (s: DemoState, targetStatus: Parameters<typeof transitionIncident>[2]['targetStatus'], extra = {}, role: 'SOC_ANALYST' | 'SOC_MANAGER' = 'SOC_ANALYST') =>
      transitionIncident(s, id, { targetStatus, ...extra }, 'analista', role, ctxAt(LATER + 10_000));

    expectApiError(() => move(state, 'BOGUS' as never), 'bad_request');
    expectApiError(() => move(state, 'CONTAINED'), 'conflict', 'illegal_transition');
    expectApiError(() => transitionIncident(state, 'x', { targetStatus: 'INVESTIGATING' }, 'a', 'SOC_ANALYST', ctxAt(LATER)), 'not_found');
    let s = move(state, 'INVESTIGATING', { reason: ' triagem ' }).state;
    expect(findIncident(s, id, ctxAt(LATER)).timeline.at(-1)?.message).toBe('Status alterado de OPEN para INVESTIGATING. Motivo: triagem');
    expectApiError(() => move(s, 'CLOSED'), 'bad_request');
    expectApiError(() => move(s, 'CLOSED', { classification: 'FALSE_POSITIVE' }), 'bad_request');
    expectApiError(() => move(s, 'CLOSED', { classification: 'TRUE_POSITIVE', resolutionSummary: 'x' }), 'conflict');
    s = move(s, 'CONTAINED').state;
    expect(findIncident(s, id, ctxAt(LATER)).containedAt).not.toBeNull();
    s = move(s, 'ERADICATED').state;
    s = move(s, 'RECOVERED').state;
    expectApiError(() => move(s, 'CLOSED', { classification: 'BENIGN_POSITIVE', resolutionSummary: 'x' }), 'conflict');
    const closed = move(s, 'CLOSED', { classification: 'TRUE_POSITIVE', resolutionSummary: ' contido ' });
    expect([closed.incident.status, closed.incident.classification, closed.incident.resolutionSummary, closed.incident.allowedTransitions]).toEqual(['CLOSED', 'TRUE_POSITIVE', 'contido', []]);
    expect(closed.incident.timeline.at(-1)?.message).toContain('Classificacao: TRUE_POSITIVE');
    const resolved = closed.state.alerts.filter((a) => incident.alertIds.includes(a.alertId));
    expect(resolved.every((a) => a.status === 'RESOLVED' && a.history.at(-1)?.reason === `Incidente ${id} encerrado`)).toBe(true);
    expectApiError(() => move(closed.state, 'INVESTIGATING'), 'conflict');
    expectApiError(() => move(s, 'CLOSED', { reason: 'x'.repeat(1001) }), 'bad_request');
  });

  it('incidente critico so fecha com SOC_MANAGER (403 closure_requires_manager)', () => {
    let { state } = run('pii-exposed', 'roberto-nogueira', 1);
    const [alert] = state.alerts;
    state = ack(state, alert.alertId);
    const { state: s1, incident } = createIncident(state, { alertIds: [alert.alertId] }, 'a', ctxAt(LATER));
    const s2 = transitionIncident(s1, incident.incidentId, { targetStatus: 'INVESTIGATING' }, 'a', 'SOC_ANALYST', ctxAt(LATER)).state;
    const close = { targetStatus: 'CLOSED' as const, classification: 'FALSE_POSITIVE' as const, resolutionSummary: 'teste' };
    expectApiError(() => transitionIncident(s2, incident.incidentId, close, 'a', 'SOC_ANALYST', ctxAt(LATER)), 'forbidden', 'closure_requires_manager');
    expect(transitionIncident(s2, incident.incidentId, close, 'gerente', 'SOC_MANAGER', ctxAt(LATER)).incident.status).toBe('CLOSED');
  });

  it('notas e passos de playbook simulados', () => {
    const { state, incident } = promoted();
    const id = incident.incidentId;
    const pb = 'playbook-conta-possivelmente-comprometida';
    const ctx = ctxAt(LATER + 20_000);
    expectApiError(() => addIncidentNote(state, id, '   ', 'a', ctx), 'bad_request');
    expect(addIncidentNote(state, id, ' hipotese ', 'a', ctx).incident.timeline.at(-1)).toMatchObject({ type: 'NOTE', message: 'hipotese' });

    expectApiError(() => executePlaybookStep(state, id, pb, 'revogar-sessoes', 'a', ctx), 'conflict');
    expectApiError(() => executePlaybookStep(state, id, 'nao-existe', 'x', 'a', ctx), 'not_found');
    expectApiError(() => executePlaybookStep(state, id, pb, 'nao-existe', 'a', ctx), 'not_found');
    const investigating = transitionIncident(state, id, { targetStatus: 'INVESTIGATING' }, 'a', 'SOC_ANALYST', ctx).state;
    const done = executePlaybookStep(investigating, id, pb, 'revogar-sessoes', 'analista', ctx);
    expect(done.incident.playbookExecutions[0]).toMatchObject({ simulated: true, automated: true, phase: 'CONTAINMENT' });
    expect(done.incident.timeline.at(-1)?.message).toContain('[SIMULADO]');
    expectApiError(() => executePlaybookStep(done.state, id, pb, 'revogar-sessoes', 'a', ctx), 'conflict');

    const recs = incidentRecommendations(done.incident);
    expect(recs[0]).toMatchObject({ rank: 1, playbookId: pb, hintCount: 1 });
    expect(recs[0].steps.find((s) => s.stepId === 'revogar-sessoes')?.executed).toBe(true);
    expect(incidentRecommendations({ ...done.incident, recommendedPlaybookId: null })[0].hintCount).toBe(0);
  });

  it('resultado simulado ou checklist', () => {
    expect(simulatedOutcome('BLOCK_ACCOUNT', 'x')).toMatch(/^\[SIMULADO\] Bloqueio temporário/);
    expect(simulatedOutcome('MANUAL_CHECKLIST', 'Validar contexto')).toBe('[CHECKLIST] Item manual registrado como concluido pelo analista: Validar contexto.');
  });
});

describe('metricas do SOC (SocMetricsCalculator)', () => {
  it('agrega media e mediana truncadas', () => {
    expect(aggregateDurations([])).toEqual({ averageSeconds: null, medianSeconds: null, sampleSize: 0 });
    expect(aggregateDurations([10, 2.9, 5])).toEqual({ averageSeconds: 5, medianSeconds: 5, sampleSize: 3 });
    expect(aggregateDurations([1, 2, 4, -8])).toEqual({ averageSeconds: 1, medianSeconds: 1, sampleSize: 4 });
  });

  it('conta por status e severidade com todas as chaves', () => {
    const { state, alerts } = stateWithAlerts();
    const s = ack(state, alerts[0].alertId, LATER + 120_000);
    const visibleAlerts: AlertResponse[] = searchAlerts(s, LATER + 200_000, { limit: 500 });
    const metrics = computeMetrics(visibleAlerts, [], LATER + 200_000);
    expect(metrics.activeAlerts).toBe(2);
    expect(metrics.activeAlertsByStatus).toEqual({ NEW: 1, ACKNOWLEDGED: 1, IN_TRIAGE: 0 });
    expect(Object.keys(metrics.alertsByStatus)).toHaveLength(6);
    expect(metrics.activeAlertsBySeverity).toEqual({ LOW: 0, MEDIUM: 1, HIGH: 1, CRITICAL: 0 });
    expect(metrics.mtta.sampleSize).toBe(1);
    expect(metrics.mttd.sampleSize).toBe(2);
    expect(metrics.mttr.sampleSize).toBe(0);
    expect([metrics.openIncidents, metrics.criticalOpenIncidents]).toEqual([0, 0]);
  });
});

describe('protecao de dados (DetokenizationService)', () => {
  const vaultState = () => run('pii-exposed', 'roberto-nogueira', 1).state;
  const tokenOf = (state: DemoState) => state.events[0].metadata.customerEmail;
  const justification = 'Confirmar o contato do titular no incidente.';

  it('classifica como o endpoint /classify', () => {
    expect(classify({ email: 'a@example.com' }).dataClassification).toBe('SENSITIVE');
  });

  it('concede com perfil, justificativa e token validos, registrando na trilha', () => {
    const state = vaultState();
    const result = detokenize(state, { token: tokenOf(state), justification, correlationId: '00000000-0000-4000-8000-000000000000' }, 'auditora', 'AUDITOR', ctxAt(LATER));
    expect(result.response).toMatchObject({ type: 'EMAIL', maskedValue: expect.stringMatching(/^c\*\*\*@e\*\*\*\.com$/) });
    expect(result.response?.value).toMatch(/@example\.com$/);
    expect(result.state.detokenizations[0]).toMatchObject({ outcome: 'GRANTED', reason: null, tokenType: 'EMAIL', actorRole: 'AUDITOR' });
    expect(JSON.stringify(result.state.detokenizations)).not.toContain(result.response?.value);
  });

  it.each([
    ['ROLE_NOT_ALLOWED', 'forbidden', { role: 'EMPLOYEE' }],
    ['INVALID_JUSTIFICATION', 'bad_request', { justification: 'curta' }],
    ['INVALID_TOKEN', 'bad_request', { token: 'nao-e-token-com-mais-de-oitenta-caracteres-'.repeat(3) }],
    ['INVALID_CORRELATION_ID', 'bad_request', { correlationId: 'abc' }],
    ['TOKEN_NOT_FOUND', 'not_found', { token: demoToken('EMAIL', 'ninguem@example.com') }],
  ] as const)('nega e audita %s', (reason, kind, over) => {
    const state = vaultState();
    const request = { token: tokenOf(state), justification, ...over };
    const role = 'role' in over ? over.role : 'SOC_ANALYST';
    const result = detokenize(state, request, 'ator', role, ctxAt(LATER));
    expect(result.error?.kind).toBe(kind);
    expect(result.error?.code).toBe(reason.toLowerCase());
    expect(result.error?.requestId).toBe(result.state.detokenizations[0].requestId);
    expect(result.state.detokenizations[0]).toMatchObject({ outcome: 'DENIED', reason });
    if (reason === 'INVALID_TOKEN') expect(result.state.detokenizations[0].token.length).toBeLessThanOrEqual(80);
  });

  it('limita 30 tentativas por ator por hora', () => {
    let state = vaultState();
    for (let i = 0; i < 30; i++) state = detokenize(state, { token: 'x', justification: '' }, 'ator', 'SOC_ANALYST', ctxAt(LATER + i)).state;
    const limited = detokenize(state, { token: tokenOf(state), justification }, 'ator', 'SOC_ANALYST', ctxAt(LATER + 100));
    expect(limited.error?.kind).toBe('rate_limited');
    expect(detokenize(state, { token: tokenOf(state), justification }, 'outro', 'SOC_ANALYST', ctxAt(LATER + 100)).response).toBeDefined();
    expect(detokenize(state, { token: tokenOf(state), justification }, 'ator', 'SOC_ANALYST', ctxAt(LATER + 3_700_000)).response).toBeDefined();
    expect(listDetokenizations(limited.state, 5)).toHaveLength(5);
    expect(listDetokenizations(limited.state)[0].reason).toBe('RATE_LIMITED');
  });

  it('justificativa e token ausentes tambem sao negados', () => {
    const state = vaultState();
    const denied = detokenize(state, { token: undefined as never, justification: undefined as never }, 'a', 'SOC_MANAGER', ctxAt(LATER));
    expect(denied.state.detokenizations[0]).toMatchObject({ reason: 'INVALID_JUSTIFICATION', justification: null, correlationId: null });
  });
});
