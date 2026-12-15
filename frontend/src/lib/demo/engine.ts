import { ApiError, uuidFromBytes, UUID_RE, type ApiErrorKind } from '../api/client';
import type {
  AlertResponse,
  AlertStatus,
  ClassifyResponse,
  CreateIncidentRequest,
  DetectionMatchResponse,
  DetokenizationDenialReason,
  DetokenizationRecordResponse,
  DetokenizeRequest,
  DetokenizeResponse,
  IncidentPlaybookRecommendation,
  IncidentResponse,
  IncidentTransitionRequest,
  RiskAssessmentResponse,
  RiskFactorResponse,
  Role,
  RunResponse,
  SensitiveDataType,
  Severity,
  SocMetricsResponse,
  StartRunRequest,
  TimeMetricResponse,
  TimelineEntryResponse,
} from '../api/types';
import { ALERT_STATUSES, INCIDENT_STATUSES } from '../api/types';
import { classifyFields, demoToken, isValidJustification, mask, tokenType } from '../dataProtection';
import {
  acceptsResponseActions,
  alertManualTargets,
  alertRequiresReason,
  canAlertTransition,
  canAlertTransitionManually,
  canIncidentTransition,
  compareSeverity,
  INCIDENT_TRANSITIONS,
  isAlertActive,
  isAlertPromotable,
  isIncidentOpen,
  maxSeverity,
  priorityFromScore,
} from '../socModel';
import { CHARACTERS, PLAYBOOKS, RULES, SCENARIOS, SIMULATED_EFFECT, type DemoCharacter, type RuleDefinition } from './catalog';

/**
 * Motor do modo demonstracao: reproduz no navegador, de forma pura e deterministica
 * (dado o contexto), o comportamento do backend - simulador, motor de deteccao, motor de
 * risco, maquinas de estado de alerta e incidente, playbooks simulados, metricas do SOC e
 * destokenizacao. Toda funcao recebe o estado e devolve um novo estado; nada aqui toca
 * rede, relogio ou armazenamento.
 */

// ---------- contexto: relogio e aleatoriedade injetados ----------

export interface Ctx {
  now: number;
  random: () => number;
}

/** PRNG pequeno e deterministico (mulberry32). */
export function mulberry32(seed: number): () => number {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

export function uuid(ctx: Ctx): string {
  const bytes = new Uint8Array(16);
  for (let i = 0; i < 16; i++) bytes[i] = Math.floor(ctx.random() * 256);
  return uuidFromBytes(bytes);
}

const iso = (ms: number) => new Date(ms).toISOString();
const ms = (isoString: string) => new Date(isoString).getTime();
const hex8 = (ctx: Ctx) => uuid(ctx).replace(/-/g, '').slice(0, 8);
const between = (ctx: Ctx, min: number, max: number) => Math.round(min + ctx.random() * (max - min));

/** Erro no mesmo formato da API (com um correlation id da propria demonstracao). */
export function demoError(ctx: Ctx, kind: ApiErrorKind, status: number, error?: string, message?: string, requestId?: string): ApiError {
  return new ApiError(kind, status, uuid(ctx), error || message ? { error, message, requestId } : null);
}

// ---------- estado ----------

/** Momento em que o item fica visivel (o pipeline e assincrono, como o Kafka). */
type Revealed<T> = T & { revealAt: number };

export interface DemoEvent {
  eventId: string;
  eventType: string;
  action: string;
  outcome: string;
  targetResourceType: string;
  targetResourceId: string;
  deviceId: string;
  deviceKnown: boolean;
  sourceIp: string;
  geo: string;
  /** Ja tokenizado (campos sensiveis viram tok_...). */
  metadata: Record<string, string>;
  actorUserId: string;
  actorRole: string;
  correlationId: string;
  occurredAt: string;
  revealAt: number;
}

export interface StoredRun extends RunResponse {
  eventIds: string[];
}

export interface VaultEntry {
  type: SensitiveDataType;
  value: string;
}

export interface DemoState {
  schema: 1;
  events: DemoEvent[];
  runs: StoredRun[];
  matches: Revealed<DetectionMatchResponse>[];
  assessments: Revealed<RiskAssessmentResponse>[];
  alerts: Revealed<AlertResponse>[];
  incidents: IncidentResponse[];
  vault: Record<string, VaultEntry>;
  detokenizations: DetokenizationRecordResponse[];
}

export const emptyState = (): DemoState => ({
  schema: 1,
  events: [],
  runs: [],
  matches: [],
  assessments: [],
  alerts: [],
  incidents: [],
  vault: {},
  detokenizations: [],
});

const strip = <T>({ revealAt: _r, ...rest }: Revealed<T>): T => rest as unknown as T;
const visible = <T>(items: Revealed<T>[], now: number) => items.filter((i) => i.revealAt <= now).map(strip);

// ---------- simulador (Scenario.java) ----------

interface GeneratedEvent {
  eventType: string;
  action: string;
  outcome: string;
  targetResourceType: string;
  targetResourceId: string;
  deviceId: string;
  deviceKnown: boolean;
  sourceIp: string;
  geo: string;
  metadata: Record<string, string>;
}

const IP_PREFIXES = ['203.0.113.', '198.51.100.', '192.0.2.'];

export function generateScenarioEvents(scenarioId: string, count: number, ctx: Ctx): GeneratedEvent[] {
  const ip = () => IP_PREFIXES[Math.floor(ctx.random() * 3)] + (1 + Math.floor(ctx.random() * 254));
  const device = (prefix: string) => `synthetic-device-${prefix}-${hex8(ctx)}`;
  const resource = (prefix: string) => `synthetic-${prefix}-${hex8(ctx)}`;
  const auth = (dev: string, known: boolean, eventType: string, outcome: string, metadata: Record<string, string> = {}): GeneratedEvent => ({
    eventType, action: 'LOGIN', outcome, targetResourceType: 'account', targetResourceId: resource('account'),
    deviceId: dev, deviceKnown: known, sourceIp: ip(), geo: 'synthetic-region', metadata,
  });
  const data = (dev: string, eventType: string, action: string, outcome: string, metadata: Record<string, string> = {}): GeneratedEvent => ({
    eventType, action, outcome, targetResourceType: 'customer-record', targetResourceId: resource('record'),
    deviceId: dev, deviceKnown: true, sourceIp: ip(), geo: 'synthetic-region', metadata,
  });
  const repeat = (n: number, make: (i: number) => GeneratedEvent) => Array.from({ length: n }, (_, i) => make(i));
  const cap = (events: GeneratedEvent[]) => events.slice(0, count);

  switch (scenarioId) {
    case 'normal': {
      const d = device('known');
      const events = [auth(d, true, 'authentication.login.success', 'SUCCESS'), ...repeat(Math.max(0, count - 2), () => data(d, 'data.access.query', 'QUERY', 'SUCCESS'))];
      if (count > 1) events.push(auth(d, true, 'authentication.logout', 'SUCCESS'));
      return cap(events);
    }
    case 'account-compromised': {
      const d = device('unknown');
      const failures = Math.max(1, count - 2);
      return cap([
        ...repeat(failures, () => auth(d, false, 'authentication.login.failure', 'FAILURE')),
        { eventType: 'device.unrecognized', action: 'LOGIN', outcome: 'FAILURE', targetResourceType: 'account', targetResourceId: resource('account'), deviceId: d, deviceKnown: false, sourceIp: ip(), geo: 'synthetic-region', metadata: {} },
        auth(d, false, 'authentication.login.success', 'SUCCESS'),
      ]);
    }
    case 'privilege-abuse': {
      const d = device('known');
      return repeat(count, () => data(d, 'data.access.export', 'EXPORT', 'SUCCESS', { outOfPattern: 'true' }));
    }
    case 'mass-query': {
      const d = device('known');
      return repeat(count, () => data(d, 'data.access.query', 'QUERY', 'SUCCESS'));
    }
    case 'atypical-export': {
      const d = device('known');
      return repeat(count, () => data(d, 'data.access.export', 'EXPORT', 'SUCCESS', { recordCount: '5000' }));
    }
    case 'pii-exposed': {
      // Valores sinteticos impossiveis de pertencer a alguem: e-mail em example.com e o
      // cartao de teste documentado. Nunca CPF (um CPF valido aleatorio poderia ser real).
      const d = device('known');
      return repeat(count, () =>
        data(d, 'data.access.sensitive.exposure', 'QUERY', 'FAILURE', {
          fieldType: 'synthetic-customer-id',
          customerEmail: `cliente.${hex8(ctx)}@example.com`,
          cardNumber: '4111111111111111',
        }),
      );
    }
    case 'admin-change': {
      const d = device('known');
      const types = ['admin.permission.changed', 'admin.account.created', 'admin.account.disabled'];
      return repeat(count, (i) => ({
        eventType: types[i % 3], action: 'ADMIN_UPDATE', outcome: 'SUCCESS', targetResourceType: 'permission',
        targetResourceId: resource('permission'), deviceId: d, deviceKnown: true, sourceIp: ip(), geo: 'synthetic-region', metadata: {},
      }));
    }
    case 'api-anomaly': {
      const d = device('known');
      return repeat(count, (i) => ({
        eventType: 'api.response.error', action: 'REQUEST', outcome: 'FAILURE', targetResourceType: 'api-endpoint',
        targetResourceId: resource('endpoint'), deviceId: d, deviceKnown: true, sourceIp: ip(), geo: 'synthetic-region',
        metadata: { httpStatus: i % 2 === 0 ? '401' : '403' },
      }));
    }
    case 'atypical-auth': {
      const d = device('known');
      return repeat(count, () => ({
        eventType: 'authentication.login.success', action: 'LOGIN', outcome: 'SUCCESS', targetResourceType: 'account',
        targetResourceId: resource('account'), deviceId: d, deviceKnown: true, sourceIp: ip(), geo: 'synthetic-unusual-region',
        metadata: { hourOfDay: '03' },
      }));
    }
    case 'unknown-device': {
      const d = device('unknown');
      return cap([
        { eventType: 'device.unrecognized', action: 'LOGIN', outcome: 'FAILURE', targetResourceType: 'account', targetResourceId: resource('account'), deviceId: d, deviceKnown: false, sourceIp: ip(), geo: 'synthetic-region', metadata: {} },
        ...repeat(Math.max(0, count - 1), () => auth(d, false, 'authentication.login.success', 'SUCCESS')),
      ]);
    }
    case 'failures-then-success': {
      const d = device('known');
      return cap([...repeat(Math.max(1, count - 1), () => auth(d, true, 'authentication.login.failure', 'FAILURE')), auth(d, true, 'authentication.login.success', 'SUCCESS')]);
    }
    case 'unauthorized-endpoint': {
      const d = device('known');
      return repeat(count, () => ({
        eventType: 'authorization.access.denied', action: 'ACCESS', outcome: 'FAILURE', targetResourceType: 'api-endpoint',
        targetResourceId: resource('endpoint'), deviceId: d, deviceKnown: true, sourceIp: ip(), geo: 'synthetic-region', metadata: {},
      }));
    }
    default:
      return [];
  }
}

// ---------- motor de deteccao (DetectionEngine + avaliadores) ----------

/** "PT10M" -> milissegundos (somente H/M/S, como nas regras). */
export function parseIsoDuration(value: string): number {
  const match = /^PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?$/.exec(value);
  if (!match) return 0;
  return ((Number(match[1] ?? 0) * 60 + Number(match[2] ?? 0)) * 60 + Number(match[3] ?? 0)) * 1000;
}

type MatchDraft = Pick<DetectionMatchResponse, 'observedValue' | 'threshold' | 'evidenceEventIds'>;

/** Avalia uma regra para um evento, dado o historico recente (do ator ou do dispositivo). */
export function evaluateRule(rule: RuleDefinition, event: DemoEvent, history: DemoEvent[]): MatchDraft | null {
  const c = rule.conditions;
  const ofRuleTypes = (e: DemoEvent) => rule.eventTypes.includes(e.eventType);
  switch (rule.evaluatorType) {
    case 'threshold-count': {
      const matches = (e: DemoEvent) => ofRuleTypes(e) && (!c.metadataKey || e.metadata[c.metadataKey] === c.metadataEquals);
      const matching = [...history.filter(matches), ...(matches(event) ? [event] : [])];
      if (matching.length < rule.threshold) return null;
      return { observedValue: matching.length, threshold: rule.threshold, evidenceEventIds: matching.map((e) => e.eventId) };
    }
    case 'single-event-flag': {
      if (c.metadataKey && event.metadata[c.metadataKey] !== c.metadataEquals) return null;
      if (c.deviceKnownEquals && event.deviceKnown !== (c.deviceKnownEquals === 'true')) return null;
      if (c.privilegedRolesIn && !c.privilegedRolesIn.split(',').includes(event.actorRole)) return null;
      return { observedValue: 1, threshold: 1, evidenceEventIds: [event.eventId] };
    }
    case 'failure-then-success': {
      if (event.eventType !== c.successEventType) return null;
      const failures = history.filter((e) => e.eventType === c.failureEventType);
      if (failures.length < rule.threshold) return null;
      return { observedValue: failures.length, threshold: rule.threshold, evidenceEventIds: [...failures.map((e) => e.eventId), event.eventId] };
    }
    case 'atypical-hour': {
      const hourText = event.metadata.hourOfDay;
      if (hourText == null) return null;
      const hour = Number(hourText);
      const start = Number(c.businessHourStart);
      if (hour >= start && hour < Number(c.businessHourEnd)) return null;
      return { observedValue: hour, threshold: start, evidenceEventIds: [event.eventId] };
    }
    case 'impossible-travel': {
      const previous = history.filter(ofRuleTypes).sort((a, b) => ms(a.occurredAt) - ms(b.occurredAt)).at(-1);
      if (!previous || previous.geo === event.geo) return null;
      return { observedValue: 1, threshold: 1, evidenceEventIds: [previous.eventId, event.eventId] };
    }
    case 'sequence-two-types': {
      const first = (c.firstEventTypes ?? '').split(',');
      const previous = history.filter((e) => first.includes(e.eventType)).sort((a, b) => ms(a.occurredAt) - ms(b.occurredAt)).at(-1);
      if (!previous) return null;
      return { observedValue: 1, threshold: 1, evidenceEventIds: [previous.eventId, event.eventId] };
    }
    case 'same-device-multiple-accounts': {
      const latest = new Map<string, string>();
      for (const e of history) if (ofRuleTypes(e)) latest.set(e.actorUserId, e.eventId);
      latest.set(event.actorUserId, event.eventId);
      if (latest.size < rule.threshold) return null;
      return { observedValue: latest.size, threshold: rule.threshold, evidenceEventIds: [...latest.values()] };
    }
    default:
      return null;
  }
}

function historyFor(rule: RuleDefinition, event: DemoEvent, events: DemoEvent[]): DemoEvent[] {
  const end = ms(event.occurredAt);
  const start = end - parseIsoDuration(rule.aggregationWindow);
  const byDevice = rule.conditions.aggregationKey === 'device';
  return events.filter((e) => {
    const t = ms(e.occurredAt);
    if (e.eventId === event.eventId || t < start || t > end) return false;
    return byDevice ? e.deviceId === event.deviceId : e.actorUserId === event.actorUserId;
  });
}

// ---------- motor de risco (RiskScoreCalculator) ----------

const SEVERITY_POINTS: Record<string, number> = { LOW: 10, MEDIUM: 25, HIGH: 45, CRITICAL: 70 };
const TACTIC_POINTS: Record<string, number> = {
  Exfiltration: 15,
  'Privilege Escalation': 15,
  'Credential Access': 12,
  Persistence: 10,
  'Initial Access': 8,
  Collection: 8,
  Discovery: 5,
};

export function riskFactors(severity: string, tactic: string, observed: number, threshold: number, priorMatches: number): RiskFactorResponse[] {
  const sev = SEVERITY_POINTS[severity] ?? 0;
  const tac = TACTIC_POINTS[tactic] ?? 5;
  const excess = observed - threshold;
  const volume =
    threshold <= 0 || excess <= 0
      ? { name: 'VOLUME_EXCEEDANCE', points: 0, detail: `Valor observado (${observed}) nao excedeu o limite (${threshold})` }
      : (() => {
          const points = Math.min(15, excess * 3);
          return { name: 'VOLUME_EXCEEDANCE', points, detail: `Valor observado (${observed}) excedeu o limite (${threshold}) em ${excess} (+${points}, limite de 15)` };
        })();
  const recurrence =
    priorMatches <= 0
      ? { name: 'ACTOR_RECURRENCE', points: 0, detail: 'Nenhuma outra correspondencia deste ator nas ultimas 24h' }
      : (() => {
          const points = Math.min(15, priorMatches * 5);
          return { name: 'ACTOR_RECURRENCE', points, detail: `${priorMatches} outra(s) correspondencia(s) deste ator nas ultimas 24h (+${points}, limite de 15)` };
        })();
  return [
    { name: 'SEVERITY', points: sev, detail: `Severidade da regra acionada: ${severity} (+${sev})` },
    { name: 'MITRE_TACTIC', points: tac, detail: `Tatica MITRE ATT&CK mapeada: ${tactic} (+${tac})` },
    volume,
    recurrence,
  ];
}

export const riskScore = (factors: RiskFactorResponse[]) => Math.max(0, Math.min(100, factors.reduce((sum, f) => sum + f.points, 0)));

// ---------- execucao do laboratorio (SimulationService -> pipeline completo) ----------

/** Intervalo entre eventos publicados: execucoes grandes ficam em ~5 s no total. */
const eventSpacing = (count: number) => Math.max(110, Math.min(480, Math.round(5200 / count)));

const withAllowedAlert = <T extends AlertResponse>(a: T): T => ({ ...a, allowedTransitions: alertManualTargets(a.status) });

/**
 * Executa um cenario e todo o pipeline que ele dispara: eventos (com tokenizacao),
 * deteccoes, avaliacoes de risco e alertas, cada item com o instante em que "chega".
 */
export function simulateRun(state: DemoState, request: StartRunRequest, ctx: Ctx): { state: DemoState; run: RunResponse } {
  const scenario = SCENARIOS.find((s) => s.id === request.scenarioId);
  if (!scenario) throw demoError(ctx, 'bad_request', 400, 'invalid_simulation_request', `Unknown scenario: ${request.scenarioId}`);
  const actor: DemoCharacter | undefined = CHARACTERS.find((c) => c.id === request.characterId);
  if (!actor) throw demoError(ctx, 'bad_request', 400, 'invalid_simulation_request', `Unknown character: ${request.characterId}`);
  const count = request.eventCount ?? scenario.defaultEventCount;
  if (!Number.isInteger(count) || count < 1 || count > 100) {
    throw demoError(ctx, 'bad_request', 400, 'invalid_simulation_request', `eventCount must be between 1 and 100 but was ${count}`);
  }

  const runId = uuid(ctx);
  const correlationId = uuid(ctx);
  const startedAt = ctx.now;
  const spacing = eventSpacing(count);
  const generated = generateScenarioEvents(scenario.id, count, ctx);

  const vault = { ...state.vault };
  const events = [...state.events];
  const matches = [...state.matches];
  const assessments = [...state.assessments];
  const alerts = [...state.alerts];
  const newEventIds: string[] = [];

  generated.forEach((g, index) => {
    const at = startedAt + 300 + index * spacing + between(ctx, 0, 60);
    const metadata: Record<string, string> = {};
    for (const [key, value] of Object.entries(g.metadata)) {
      const sensitive = classifyFields({ [key]: value }).sensitiveFields[0];
      if (sensitive) {
        const token = demoToken(sensitive.type, value);
        vault[token] = { type: sensitive.type, value };
        metadata[key] = token;
      } else {
        metadata[key] = value;
      }
    }
    const event: DemoEvent = {
      eventId: uuid(ctx),
      ...g,
      metadata,
      actorUserId: actor.userId,
      actorRole: actor.role,
      correlationId,
      occurredAt: iso(at),
      revealAt: at,
    };
    newEventIds.push(event.eventId);

    for (const rule of RULES) {
      if (!rule.enabled || !rule.eventTypes.includes(event.eventType)) continue;
      const draft = evaluateRule(rule, event, historyFor(rule, event, events));
      if (!draft) continue;
      const detectedAt = at + between(ctx, 280, 650);
      const priorMatches = matches.filter(
        (m) => m.actorUserId === actor.userId && ms(m.detectedAt) <= detectedAt && ms(m.detectedAt) > detectedAt - 86_400_000,
      ).length;
      const match: Revealed<DetectionMatchResponse> = {
        matchId: uuid(ctx),
        ruleId: rule.id,
        ruleName: rule.name,
        actorUserId: actor.userId,
        ...draft,
        severity: rule.severity,
        riskScore: rule.baseRiskScore,
        mitreTactic: rule.mitreTactic,
        mitreTechnique: rule.mitreTechnique,
        recommendedPlaybook: rule.recommendedPlaybook,
        correlationId,
        detectedAt: iso(detectedAt),
        revealAt: detectedAt,
      };
      matches.push(match);

      const computedAt = detectedAt + between(ctx, 220, 480);
      const factors = riskFactors(rule.severity, rule.mitreTactic, draft.observedValue, draft.threshold, priorMatches);
      const score = riskScore(factors);
      const assessment: Revealed<RiskAssessmentResponse> = {
        assessmentId: uuid(ctx),
        matchId: match.matchId,
        ruleId: rule.id,
        ruleName: rule.name,
        actorUserId: actor.userId,
        correlationId,
        severity: rule.severity,
        mitreTactic: rule.mitreTactic,
        score,
        factors,
        computedAt: iso(computedAt),
        revealAt: computedAt,
      };
      assessments.push(assessment);

      const createdAt = computedAt + between(ctx, 180, 420);
      alerts.push(
        withAllowedAlert({
          alertId: uuid(ctx),
          assessmentId: assessment.assessmentId,
          matchId: match.matchId,
          ruleId: rule.id,
          ruleName: rule.name,
          actorUserId: actor.userId,
          correlationId,
          severity: rule.severity,
          priority: priorityFromScore(score),
          status: 'NEW',
          mitreTactic: rule.mitreTactic,
          mitreTechnique: rule.mitreTechnique,
          riskScore: score,
          riskFactors: factors,
          evidenceEventIds: draft.evidenceEventIds,
          recommendedPlaybookId: rule.recommendedPlaybook,
          assignee: null,
          incidentId: null,
          detectedAt: match.detectedAt,
          createdAt: iso(createdAt),
          acknowledgedAt: null,
          resolvedAt: null,
          updatedAt: iso(createdAt),
          history: [],
          allowedTransitions: [],
          revealAt: createdAt,
        }),
      );
    }
    events.push(event);
  });

  const completedAt = startedAt + 300 + (generated.length - 1) * spacing + 80;
  const run: StoredRun = {
    runId,
    scenarioId: scenario.id,
    characterId: actor.id,
    correlationId,
    requestedEventCount: count,
    publishedEventCount: generated.length,
    status: 'COMPLETED',
    startedAt: iso(startedAt),
    completedAt: iso(completedAt),
    eventIds: newEventIds,
  };
  return {
    state: { ...state, vault, events, matches, assessments, alerts, runs: [...state.runs, run] },
    run: viewRun(run, events, ctx.now),
  };
}

/** Visao de uma execucao num instante: eventos publicados ate agora e status. */
export function viewRun(run: StoredRun, events: DemoEvent[], now: number): RunResponse {
  const published = events.filter((e) => run.eventIds.includes(e.eventId) && e.revealAt <= now).length;
  const done = run.completedAt !== null && ms(run.completedAt) <= now;
  const { eventIds: _ids, ...base } = run;
  return { ...base, publishedEventCount: done ? run.eventIds.length : published, status: done ? 'COMPLETED' : 'RUNNING', completedAt: done ? run.completedAt : null };
}

export const runEvents = (state: DemoState, correlationId: string, now: number) =>
  state.events.filter((e) => e.correlationId === correlationId && e.revealAt <= now).map(strip);

export const visibleMatches = (state: DemoState, now: number, correlationId?: string) =>
  visible(state.matches, now).filter((m) => !correlationId || m.correlationId === correlationId);

export const visibleAssessments = (state: DemoState, now: number, correlationId?: string) =>
  visible(state.assessments, now).filter((a) => !correlationId || a.correlationId === correlationId);

/** GET /api/v1/soc/alerts: filtros opcionais, mais recentes primeiro. */
export function searchAlerts(state: DemoState, now: number, filter: { status?: AlertStatus; severity?: Severity; limit?: number }): AlertResponse[] {
  return visible(state.alerts, now)
    .filter((a) => (!filter.status || a.status === filter.status) && (!filter.severity || a.severity === filter.severity))
    .sort((a, b) => ms(b.createdAt) - ms(a.createdAt))
    .slice(0, Math.max(1, Math.min(500, filter.limit ?? 100)));
}

export function findAlert(state: DemoState, now: number, alertId: string, ctx: Ctx): AlertResponse {
  const alert = state.alerts.find((a) => a.alertId === alertId && a.revealAt <= now);
  if (!alert) throw demoError(ctx, 'not_found', 404);
  return strip(alert);
}

// ---------- ciclo de vida do alerta (Alert.transitionTo / AlertService) ----------

function applyAlertTransition(alert: Revealed<AlertResponse>, target: AlertStatus, actor: string, reason: string | null, at: number): Revealed<AlertResponse> {
  return withAllowedAlert({
    ...alert,
    status: target,
    acknowledgedAt: alert.acknowledgedAt ?? (target === 'ACKNOWLEDGED' ? iso(at) : null),
    resolvedAt: target === 'RESOLVED' || target === 'FALSE_POSITIVE' ? iso(at) : null,
    updatedAt: iso(at),
    history: [...alert.history, { fromStatus: alert.status, toStatus: target, actor, at: iso(at), reason }],
  });
}

export function transitionAlert(state: DemoState, alertId: string, target: AlertStatus, reasonInput: string | undefined, actor: string, ctx: Ctx): { state: DemoState; alert: AlertResponse } {
  const current = state.alerts.find((a) => a.alertId === alertId && a.revealAt <= ctx.now);
  if (!current) throw demoError(ctx, 'not_found', 404);
  if (!ALERT_STATUSES.includes(target)) throw demoError(ctx, 'bad_request', 400, 'invalid_request', 'Corpo ou parametro da requisicao invalido.');
  if ((reasonInput?.length ?? 0) > 1000) throw demoError(ctx, 'bad_request', 400, 'invalid_request', 'A requisicao nao passou na validacao.');
  if (!canAlertTransitionManually(current.status, target)) {
    throw demoError(ctx, 'conflict', 409, 'illegal_transition', `Transition ${current.status} -> ${target} is not allowed`);
  }
  const reason = reasonInput?.trim() ? reasonInput.trim() : null;
  if (!reason && alertRequiresReason(current.status, target)) {
    throw demoError(ctx, 'bad_request', 400, 'invalid_request', `A reason is required for transition ${current.status} -> ${target}`);
  }
  const updated = applyAlertTransition(current, target, actor, reason, ctx.now);
  return { state: { ...state, alerts: state.alerts.map((a) => (a.alertId === alertId ? updated : a)) }, alert: strip(updated) };
}

const USERNAME_RE = /^[A-Za-z0-9._-]{3,64}$/;

export function assignAlert(state: DemoState, alertId: string, assignee: string, ctx: Ctx): { state: DemoState; alert: AlertResponse } {
  const current = state.alerts.find((a) => a.alertId === alertId && a.revealAt <= ctx.now);
  if (!current) throw demoError(ctx, 'not_found', 404);
  if (!USERNAME_RE.test(assignee)) throw demoError(ctx, 'bad_request', 400, 'invalid_request', 'A requisicao nao passou na validacao.');
  if (!isAlertActive(current.status)) throw demoError(ctx, 'conflict', 409, 'illegal_transition', `Alert in status ${current.status} cannot be reassigned`);
  const updated = { ...current, assignee, updatedAt: iso(ctx.now) };
  return { state: { ...state, alerts: state.alerts.map((a) => (a.alertId === alertId ? updated : a)) }, alert: strip(updated) };
}

// ---------- incidente (Incident.java / IncidentService) ----------

const withAllowedIncident = (i: IncidentResponse): IncidentResponse => ({ ...i, allowedTransitions: INCIDENT_TRANSITIONS[i.status] });
const entry = (ctx: Ctx, type: TimelineEntryResponse['type'], actor: string, at: number, message: string): TimelineEntryResponse => ({
  entryId: uuid(ctx),
  type,
  actor,
  at: iso(at),
  message,
});

/** PlaybookRecommender: cobertura de regras, depois indicacoes, depois id. */
export function recommendPlaybooks(ruleIds: string[], hintedPlaybookIds: string[]) {
  const distinct = [...new Set(ruleIds)].sort();
  return PLAYBOOKS.map((playbook) => {
    const matched = distinct.filter((r) => playbook.applicableRuleIds.includes(r));
    const hints = hintedPlaybookIds.filter((h) => h === playbook.playbookId).length;
    const coverage = matched.length === 0 ? 'Nao cobre diretamente as regras acionadas' : `Cobre ${matched.length} regra(s) acionada(s): ${matched.join(', ')}`;
    const hinted = hints === 0 ? 'nenhuma regra de deteccao o indica como playbook padrao' : `indicado como playbook padrao por ${hints} alerta(s)`;
    return { playbook, matched, hints, rationale: `${coverage}; ${hinted}.` };
  })
    .filter((r) => r.matched.length > 0 || r.hints > 0)
    .sort((a, b) => b.matched.length - a.matched.length || b.hints - a.hints || a.playbook.playbookId.localeCompare(b.playbook.playbookId));
}

export function createIncident(state: DemoState, request: CreateIncidentRequest, actor: string, ctx: Ctx): { state: DemoState; incident: IncidentResponse } {
  const ids = request.alertIds ?? [];
  if (ids.length === 0 || ids.length > 50 || ids.some((id) => !UUID_RE.test(id))) {
    throw demoError(ctx, 'bad_request', 400, 'invalid_request', 'A requisicao nao passou na validacao.');
  }
  if ((request.title?.length ?? 0) > 200 || (request.assignee && !USERNAME_RE.test(request.assignee))) {
    throw demoError(ctx, 'bad_request', 400, 'invalid_request', 'A requisicao nao passou na validacao.');
  }
  const alerts = ids.map((id) => state.alerts.find((a) => a.alertId === id && a.revealAt <= ctx.now));
  if (alerts.some((a) => !a)) throw demoError(ctx, 'not_found', 404);
  const linked = alerts as Revealed<AlertResponse>[];
  const blocked = linked.find((a) => !isAlertPromotable(a.status));
  if (blocked) {
    throw demoError(ctx, 'conflict', 409, 'illegal_transition', `Alert ${blocked.alertId} cannot be promoted from status ${blocked.status}`);
  }
  const recommendations = recommendPlaybooks(
    linked.map((a) => a.ruleId),
    linked.map((a) => a.recommendedPlaybookId).filter((p): p is string => p != null),
  );
  const recommendedPlaybookId = recommendations[0]?.playbook.playbookId ?? null;
  const incidentId = uuid(ctx);
  const now = ctx.now;
  const leading = [...linked].sort((a, b) => compareSeverity(b.severity, a.severity) || b.riskScore - a.riskScore)[0];
  const title = request.title?.trim() ? request.title.trim() : `Incidente: ${leading.ruleName}`.slice(0, 200);
  const evidence = linked.flatMap((a) => [
    { evidenceId: uuid(ctx), type: 'ALERT' as const, reference: a.alertId, description: `Alerta ${a.ruleId} - ${a.ruleName} (risco ${a.riskScore})`, addedBy: actor, addedAt: iso(now) },
    ...a.evidenceEventIds.map((eventId) => ({
      evidenceId: uuid(ctx),
      type: 'SECURITY_EVENT' as const,
      reference: eventId,
      description: `Evento que acionou ${a.ruleId}`,
      addedBy: actor,
      addedAt: iso(now),
    })),
  ]);
  const timeline = [
    entry(
      ctx,
      'CREATED',
      actor,
      now,
      `Incidente aberto a partir de ${linked.length} alerta(s): ${linked.map((a) => a.alertId).join(', ')}${recommendedPlaybookId ? `. Playbook recomendado: ${recommendedPlaybookId}` : ''}`,
    ),
  ];
  const assignee = request.assignee?.trim() ? request.assignee.trim() : null;
  if (assignee) timeline.push(entry(ctx, 'ASSIGNED', actor, now, `Responsavel definido: ${assignee}`));
  const incident = withAllowedIncident({
    incidentId,
    title,
    severity: maxSeverity(linked.map((a) => a.severity)),
    status: 'OPEN',
    classification: null,
    resolutionSummary: null,
    alertIds: linked.map((a) => a.alertId),
    ruleIds: [...new Set(linked.map((a) => a.ruleId))].sort(),
    affectedUserIds: [...new Set(linked.map((a) => a.actorUserId))].sort(),
    correlationIds: [...new Set(linked.map((a) => a.correlationId))].sort(),
    assignee,
    recommendedPlaybookId,
    evidence,
    timeline,
    playbookExecutions: [],
    createdBy: actor,
    createdAt: iso(now),
    updatedAt: iso(now),
    containedAt: null,
    closedAt: null,
    allowedTransitions: [],
  });
  const escalated = state.alerts.map((a) =>
    ids.includes(a.alertId) ? { ...applyAlertTransition(a, 'ESCALATED', actor, `Promovido ao incidente ${incidentId}`, now), incidentId } : a,
  );
  return { state: { ...state, alerts: escalated, incidents: [...state.incidents, incident] }, incident };
}

export function searchIncidents(state: DemoState, filter: { status?: IncidentResponse['status']; severity?: Severity; limit?: number }): IncidentResponse[] {
  return state.incidents
    .filter((i) => (!filter.status || i.status === filter.status) && (!filter.severity || i.severity === filter.severity))
    .sort((a, b) => ms(b.createdAt) - ms(a.createdAt))
    .slice(0, Math.max(1, Math.min(500, filter.limit ?? 100)));
}

function loadIncident(state: DemoState, incidentId: string, ctx: Ctx): IncidentResponse {
  const incident = state.incidents.find((i) => i.incidentId === incidentId);
  if (!incident) throw demoError(ctx, 'not_found', 404);
  return incident;
}

export const findIncident = loadIncident;

const replaceIncident = (state: DemoState, incident: IncidentResponse): DemoState => ({
  ...state,
  incidents: state.incidents.map((i) => (i.incidentId === incident.incidentId ? withAllowedIncident(incident) : i)),
});

export function transitionIncident(
  state: DemoState,
  incidentId: string,
  request: IncidentTransitionRequest,
  actor: string,
  role: Role,
  ctx: Ctx,
): { state: DemoState; incident: IncidentResponse } {
  const current = loadIncident(state, incidentId, ctx);
  const target = request.targetStatus;
  if (!INCIDENT_STATUSES.includes(target) || (request.reason?.length ?? 0) > 1000 || (request.resolutionSummary?.length ?? 0) > 4000) {
    throw demoError(ctx, 'bad_request', 400, 'invalid_request', 'A requisicao nao passou na validacao.');
  }
  if (target === 'CLOSED' && current.severity === 'CRITICAL' && role !== 'SOC_MANAGER') {
    throw demoError(ctx, 'forbidden', 403, 'closure_requires_manager', 'Encerrar incidente CRITICAL exige o perfil SOC_MANAGER.');
  }
  if (!canIncidentTransition(current.status, target)) {
    throw demoError(ctx, 'conflict', 409, 'illegal_transition', `Transition ${current.status} -> ${target} is not allowed`);
  }
  let { classification, resolutionSummary, closedAt } = current;
  if (target === 'CLOSED') {
    if (!request.classification) throw demoError(ctx, 'bad_request', 400, 'invalid_request', 'classification is required to close an incident');
    if (!request.resolutionSummary?.trim()) throw demoError(ctx, 'bad_request', 400, 'invalid_request', 'resolutionSummary is required to close an incident');
    if (current.status === 'INVESTIGATING' && request.classification === 'TRUE_POSITIVE') {
      throw demoError(ctx, 'conflict', 409, 'illegal_transition', 'A true positive must go through containment, eradication and recovery before closing');
    }
    if (current.status === 'RECOVERED' && request.classification !== 'TRUE_POSITIVE') {
      throw demoError(ctx, 'conflict', 409, 'illegal_transition', 'An incident that was contained and recovered must be closed as TRUE_POSITIVE');
    }
    classification = request.classification;
    resolutionSummary = request.resolutionSummary.trim();
    closedAt = iso(ctx.now);
  }
  const reason = request.reason?.trim() ? request.reason.trim() : null;
  const message = `Status alterado de ${current.status} para ${target}${reason ? `. Motivo: ${reason}` : ''}${target === 'CLOSED' ? `. Classificacao: ${classification}` : ''}`;
  const updated: IncidentResponse = {
    ...current,
    status: target,
    classification,
    resolutionSummary,
    closedAt,
    containedAt: target === 'CONTAINED' ? iso(ctx.now) : current.containedAt,
    updatedAt: iso(ctx.now),
    timeline: [...current.timeline, entry(ctx, 'STATUS_CHANGED', actor, ctx.now, message)],
  };
  let next = replaceIncident(state, updated);
  if (target === 'CLOSED') {
    next = {
      ...next,
      alerts: next.alerts.map((a) =>
        current.alertIds.includes(a.alertId) && a.status === 'ESCALATED' && a.incidentId === incidentId && canAlertTransition('ESCALATED', 'RESOLVED')
          ? applyAlertTransition(a, 'RESOLVED', actor, `Incidente ${incidentId} encerrado`, ctx.now)
          : a,
      ),
    };
  }
  return { state: next, incident: withAllowedIncident(updated) };
}

export function addIncidentNote(state: DemoState, incidentId: string, text: string, actor: string, ctx: Ctx): { state: DemoState; incident: IncidentResponse } {
  const current = loadIncident(state, incidentId, ctx);
  if (!text?.trim() || text.length > 4000) throw demoError(ctx, 'bad_request', 400, 'invalid_request', 'A requisicao nao passou na validacao.');
  const updated = { ...current, updatedAt: iso(ctx.now), timeline: [...current.timeline, entry(ctx, 'NOTE', actor, ctx.now, text.trim())] };
  return { state: replaceIncident(state, updated), incident: withAllowedIncident(updated) };
}

export function incidentRecommendations(incident: IncidentResponse): IncidentPlaybookRecommendation[] {
  const hinted = incident.recommendedPlaybookId ? [incident.recommendedPlaybookId] : [];
  return recommendPlaybooks(incident.ruleIds, hinted).map((r, index) => ({
    rank: index + 1,
    playbookId: r.playbook.playbookId,
    name: r.playbook.name,
    description: r.playbook.description,
    mitreTechniques: r.playbook.mitreTechniques,
    matchedRuleIds: r.matched,
    hintCount: r.hints,
    rationale: r.rationale,
    steps: r.playbook.steps.map((s) => ({
      ...s,
      executed: incident.playbookExecutions.some((e) => e.playbookId === r.playbook.playbookId && e.stepId === s.stepId),
    })),
  }));
}

/** SimulatedStepResult.of: nada real e executado; o resultado so e registrado. */
export function simulatedOutcome(actionType: string, stepTitle: string): string {
  const effect = SIMULATED_EFFECT[actionType];
  return effect
    ? `[SIMULADO] ${effect}. Nenhuma acao real foi executada em contas, sessoes, dispositivos ou sistemas.`
    : `[CHECKLIST] Item manual registrado como concluido pelo analista: ${stepTitle}.`;
}

export function executePlaybookStep(
  state: DemoState,
  incidentId: string,
  playbookId: string,
  stepId: string,
  actor: string,
  ctx: Ctx,
): { state: DemoState; incident: IncidentResponse } {
  const current = loadIncident(state, incidentId, ctx);
  const playbook = PLAYBOOKS.find((p) => p.playbookId === playbookId);
  const step = playbook?.steps.find((s) => s.stepId === stepId);
  if (!playbook || !step) throw demoError(ctx, 'not_found', 404);
  if (!acceptsResponseActions(current.status)) {
    throw demoError(ctx, 'conflict', 409, 'illegal_transition', `Playbook steps cannot be executed while the incident is ${current.status}`);
  }
  if (current.playbookExecutions.some((e) => e.playbookId === playbookId && e.stepId === stepId)) {
    throw demoError(ctx, 'conflict', 409, 'illegal_transition', `Step ${playbookId}/${stepId} was already executed for this incident`);
  }
  const outcome = simulatedOutcome(step.actionType, step.title);
  const execution = {
    executionId: uuid(ctx),
    playbookId,
    stepId,
    stepTitle: step.title,
    phase: step.phase,
    actionType: step.actionType,
    automated: step.automated,
    simulated: true,
    outcome,
    executedBy: actor,
    executedAt: iso(ctx.now),
  };
  const updated = {
    ...current,
    updatedAt: iso(ctx.now),
    playbookExecutions: [...current.playbookExecutions, execution],
    timeline: [...current.timeline, entry(ctx, 'PLAYBOOK_STEP_EXECUTED', actor, ctx.now, `${playbookId} / ${step.title}: ${outcome}`)],
  };
  return { state: replaceIncident(state, updated), incident: withAllowedIncident(updated) };
}

// ---------- metricas do SOC (SocMetricsCalculator) ----------

export function aggregateDurations(seconds: number[]): TimeMetricResponse {
  if (seconds.length === 0) return { averageSeconds: null, medianSeconds: null, sampleSize: 0 };
  const sorted = seconds.map((s) => Math.max(0, Math.floor(s))).sort((a, b) => a - b);
  const size = sorted.length;
  const sum = sorted.reduce((acc, s) => acc + s, 0);
  const median = size % 2 === 1 ? sorted[(size - 1) / 2] : Math.floor((sorted[size / 2 - 1] + sorted[size / 2]) / 2);
  return { averageSeconds: Math.floor(sum / size), medianSeconds: median, sampleSize: size };
}

function countBy<T>(items: T[], keys: string[], key: (item: T) => string): Record<string, number> {
  const counts: Record<string, number> = Object.fromEntries(keys.map((k) => [k, 0]));
  for (const item of items) counts[key(item)] = (counts[key(item)] ?? 0) + 1;
  return counts;
}

const SEVERITY_KEYS: Severity[] = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];

export function computeMetrics(alerts: AlertResponse[], incidents: IncidentResponse[], now: number): SocMetricsResponse {
  const active = alerts.filter((a) => isAlertActive(a.status));
  const open = incidents.filter((i) => isIncidentOpen(i.status));
  const seconds = (from: string, to: string) => (ms(to) - ms(from)) / 1000;
  return {
    generatedAt: iso(now),
    activeAlerts: active.length,
    activeAlertsByStatus: countBy(active, ['NEW', 'ACKNOWLEDGED', 'IN_TRIAGE'], (a) => a.status),
    activeAlertsBySeverity: countBy(active, SEVERITY_KEYS, (a) => a.severity),
    alertsByStatus: countBy(alerts, ALERT_STATUSES, (a) => a.status),
    openIncidents: open.length,
    openIncidentsBySeverity: countBy(open, SEVERITY_KEYS, (i) => i.severity),
    incidentsByStatus: countBy(incidents, INCIDENT_STATUSES, (i) => i.status),
    criticalOpenIncidents: open.filter((i) => i.severity === 'CRITICAL').length,
    mttd: aggregateDurations(alerts.map((a) => seconds(a.detectedAt, a.createdAt))),
    mtta: aggregateDurations(alerts.filter((a) => a.acknowledgedAt).map((a) => seconds(a.createdAt, a.acknowledgedAt as string))),
    mttr: aggregateDurations(incidents.filter((i) => i.closedAt).map((i) => seconds(i.createdAt, i.closedAt as string))),
  };
}

// ---------- protecao de dados (DetokenizationService) ----------

export const classify = (fields: Record<string, string>): ClassifyResponse => classifyFields(fields);

export function detokenize(
  state: DemoState,
  request: DetokenizeRequest,
  actor: string,
  role: Role,
  ctx: Ctx,
): { state: DemoState; response?: DetokenizeResponse; error?: ApiError } {
  const requestId = uuid(ctx);
  const type = tokenType(request.token);
  const record = (outcome: 'GRANTED' | 'DENIED', reason: DetokenizationDenialReason | null): DetokenizationRecordResponse => ({
    requestId,
    actor,
    actorRole: role,
    token: type ? request.token : mask('PIX_KEY', (request.token ?? '').slice(0, 80)),
    tokenType: type,
    justification: request.justification?.trim() ? request.justification.trim() : null,
    correlationId: request.correlationId?.trim() ? request.correlationId.trim() : null,
    outcome,
    reason,
    requestedAt: iso(ctx.now),
  });
  const deny = (reason: DetokenizationDenialReason) => {
    const statusByReason: Record<DetokenizationDenialReason, [ApiErrorKind, number, string]> = {
      ROLE_NOT_ALLOWED: ['forbidden', 403, 'Acesso negado para o perfil atual.'],
      INVALID_JUSTIFICATION: ['bad_request', 400, 'Justificativa obrigatoria, com o tamanho minimo exigido pela politica (padrao: 20 caracteres).'],
      INVALID_TOKEN: ['bad_request', 400, 'Token em formato invalido.'],
      INVALID_CORRELATION_ID: ['bad_request', 400, 'correlationId deve ser um UUID.'],
      RATE_LIMITED: ['rate_limited', 429, 'Limite de solicitacoes de destokenizacao atingido; tente mais tarde.'],
      TOKEN_NOT_FOUND: ['not_found', 404, 'Token nao encontrado.'],
      INTEGRITY_FAILURE: ['server', 500, 'Nao foi possivel recuperar o valor protegido.'],
    };
    const [kind, status, message] = statusByReason[reason];
    return {
      state: { ...state, detokenizations: [record('DENIED', reason), ...state.detokenizations] },
      error: demoError(ctx, kind, status, reason.toLowerCase(), message, requestId),
    };
  };
  if (!['SOC_ANALYST', 'SOC_MANAGER', 'AUDITOR'].includes(role)) return deny('ROLE_NOT_ALLOWED');
  if (!isValidJustification(request.justification ?? '')) return deny('INVALID_JUSTIFICATION');
  if (!type) return deny('INVALID_TOKEN');
  if (request.correlationId?.trim() && !UUID_RE.test(request.correlationId.trim())) return deny('INVALID_CORRELATION_ID');
  const recent = state.detokenizations.filter((d) => d.actor === actor && ms(d.requestedAt) > ctx.now - 3_600_000).length;
  if (recent >= 30) return deny('RATE_LIMITED');
  const entry = state.vault[request.token];
  if (!entry) return deny('TOKEN_NOT_FOUND');
  return {
    state: { ...state, detokenizations: [record('GRANTED', null), ...state.detokenizations] },
    response: { requestId, token: request.token, type: entry.type, value: entry.value, maskedValue: mask(entry.type, entry.value), grantedAt: iso(ctx.now) },
  };
}

export function listDetokenizations(state: DemoState, limit = 50): DetokenizationRecordResponse[] {
  return [...state.detokenizations].sort((a, b) => ms(b.requestedAt) - ms(a.requestedAt)).slice(0, Math.max(1, Math.min(limit, 200)));
}
