import { useMemo } from 'react';
import { ApiError, type ApiClient } from './api/client';
import type {
  AlertResponse,
  AlertStatus,
  CharacterResponse,
  ClassifyResponse,
  CreateIncidentRequest,
  DetectionMatchResponse,
  DetectionRuleResponse,
  DetokenizationRecordResponse,
  DetokenizeRequest,
  DetokenizeResponse,
  IncidentPlaybookRecommendation,
  IncidentResponse,
  IncidentStatus,
  IncidentTransitionRequest,
  RiskAssessmentResponse,
  Role,
  RunResponse,
  ScenarioResponse,
  Severity,
  SocMetricsResponse,
  StartRunRequest,
} from './api/types';
import { CHARACTERS, RULES, SCENARIOS, toCharacterResponse, toRuleResponse } from './demo/catalog';
import * as engine from './demo/engine';
import type { DemoEvent } from './demo/engine';
import { demoCtx, demoState, updateDemo } from './demo/store';
import { liveClient, syntheticUsername, useSession, type Mode } from './session';
import { can, type Capability } from './socModel';

/**
 * Camada de acesso a dados (ADR-007): a mesma interface com duas implementacoes. As
 * paginas so conhecem DataGateway; LIVE fala com a API REST, DEMO com o motor local.
 */
export interface DataGateway {
  mode: Mode;
  metrics(): Promise<SocMetricsResponse>;
  alerts(filter?: { status?: AlertStatus; severity?: Severity; limit?: number }): Promise<AlertResponse[]>;
  alert(alertId: string): Promise<AlertResponse>;
  transitionAlert(alertId: string, targetStatus: AlertStatus, reason?: string): Promise<AlertResponse>;
  assignAlert(alertId: string, assignee: string): Promise<AlertResponse>;
  incidents(filter?: { status?: IncidentStatus; severity?: Severity; limit?: number }): Promise<IncidentResponse[]>;
  incident(incidentId: string): Promise<IncidentResponse>;
  createIncident(request: CreateIncidentRequest): Promise<IncidentResponse>;
  transitionIncident(incidentId: string, request: IncidentTransitionRequest): Promise<IncidentResponse>;
  addNote(incidentId: string, text: string): Promise<IncidentResponse>;
  recommendations(incidentId: string): Promise<IncidentPlaybookRecommendation[]>;
  executeStep(incidentId: string, playbookId: string, stepId: string): Promise<IncidentResponse>;
  rules(): Promise<DetectionRuleResponse[]>;
  matches(correlationId?: string): Promise<DetectionMatchResponse[]>;
  assessments(correlationId?: string): Promise<RiskAssessmentResponse[]>;
  scenarios(): Promise<ScenarioResponse[]>;
  characters(): Promise<CharacterResponse[]>;
  startRun(request: StartRunRequest): Promise<RunResponse>;
  run(runId: string): Promise<RunResponse>;
  /** Eventos publicados de uma execucao (a API nao expoe; null no modo ao vivo). */
  runEvents(correlationId: string): Promise<Omit<DemoEvent, 'revealAt'>[] | null>;
  classify(fields: Record<string, string>): Promise<ClassifyResponse>;
  detokenize(request: DetokenizeRequest): Promise<DetokenizeResponse>;
  detokenizations(limit?: number): Promise<DetokenizationRecordResponse[]>;
  /** Tokens conhecidos para escolher na tela (somente demonstracao). */
  knownTokens(): Promise<{ token: string; type: string }[]>;
}

const query = (params: Record<string, string | number | undefined>) => {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) if (value !== undefined && value !== '') search.set(key, String(value));
  const text = search.toString();
  return text ? `?${text}` : '';
};
const seg = encodeURIComponent;

export function liveGateway(client: ApiClient): DataGateway {
  return {
    mode: 'LIVE',
    metrics: () => client.get('/api/v1/soc/metrics'),
    alerts: (f = {}) => client.get(`/api/v1/soc/alerts${query({ status: f.status, severity: f.severity, limit: f.limit })}`),
    alert: (id) => client.get(`/api/v1/soc/alerts/${seg(id)}`),
    transitionAlert: (id, targetStatus, reason) => client.post(`/api/v1/soc/alerts/${seg(id)}/transitions`, { targetStatus, reason: reason || undefined }),
    assignAlert: (id, assignee) => client.put(`/api/v1/soc/alerts/${seg(id)}/assignee`, { assignee }),
    incidents: (f = {}) => client.get(`/api/v1/soc/incidents${query({ status: f.status, severity: f.severity, limit: f.limit })}`),
    incident: (id) => client.get(`/api/v1/soc/incidents/${seg(id)}`),
    createIncident: (request) => client.post('/api/v1/soc/incidents', request),
    transitionIncident: (id, request) => client.post(`/api/v1/soc/incidents/${seg(id)}/transitions`, request),
    addNote: (id, text) => client.post(`/api/v1/soc/incidents/${seg(id)}/notes`, { text }),
    recommendations: (id) => client.get(`/api/v1/soc/incidents/${seg(id)}/playbook-recommendations`),
    executeStep: (id, playbookId, stepId) => client.post(`/api/v1/soc/incidents/${seg(id)}/playbook-executions`, { playbookId, stepId }),
    rules: () => client.get('/api/v1/detection/rules'),
    matches: (correlationId) => client.get(`/api/v1/detection/matches${query({ correlationId })}`),
    assessments: (correlationId) => client.get(`/api/v1/risk/assessments${query({ correlationId })}`),
    scenarios: () => client.get('/api/v1/simulation/scenarios'),
    characters: () => client.get('/api/v1/simulation/characters'),
    startRun: (request) => client.post('/api/v1/simulation/runs', request),
    run: (runId) => client.get(`/api/v1/simulation/runs/${seg(runId)}`),
    runEvents: async () => null,
    classify: (fields) => client.post('/api/v1/data-protection/classify', { fields }),
    detokenize: (request) => client.post('/api/v1/data-protection/detokenize', request),
    detokenizations: (limit = 50) => client.get(`/api/v1/data-protection/detokenizations${query({ limit })}`),
    knownTokens: async () => [],
  };
}

/** Latencia curta e variavel: os estados de carregamento tambem aparecem na demonstracao. */
const latency = () => new Promise<void>((resolve) => setTimeout(resolve, 120 + Math.random() * 220));

export function demoGateway(identity: () => { username: string; role: Role }, delay: () => Promise<void> = latency): DataGateway {
  const guard = (capability: Capability) => {
    if (!can(identity().role, capability)) {
      throw new ApiError('forbidden', 403, engine.uuid(demoCtx()), { error: 'access_denied', message: 'Acesso negado.' });
    }
  };
  const call = async <T>(capability: Capability | null, fn: () => T): Promise<T> => {
    await delay();
    if (capability) guard(capability);
    return fn();
  };
  const now = () => Date.now();

  return {
    mode: 'DEMO',
    metrics: () => call('soc.metrics', () => engine.computeMetrics(engine.searchAlerts(demoState(), now(), { limit: 500 }), demoState().incidents, now())),
    alerts: (f = {}) => call('soc.alerts', () => engine.searchAlerts(demoState(), now(), f)),
    alert: (id) => call('soc.alerts', () => engine.findAlert(demoState(), now(), id, demoCtx())),
    transitionAlert: (id, target, reason) =>
      call('soc.alerts', () => updateDemo((s, ctx) => engine.transitionAlert(s, id, target, reason, identity().username, ctx)).alert),
    assignAlert: (id, assignee) => call('soc.alerts', () => updateDemo((s, ctx) => engine.assignAlert(s, id, assignee, ctx)).alert),
    incidents: (f = {}) => call('soc.incidents', () => engine.searchIncidents(demoState(), f)),
    incident: (id) => call('soc.incidents', () => engine.findIncident(demoState(), id, demoCtx())),
    createIncident: (request) => call('soc.incidents', () => updateDemo((s, ctx) => engine.createIncident(s, request, identity().username, ctx)).incident),
    transitionIncident: (id, request) =>
      call('soc.incidents', () => updateDemo((s, ctx) => engine.transitionIncident(s, id, request, identity().username, identity().role, ctx)).incident),
    addNote: (id, text) => call('soc.incidents', () => updateDemo((s, ctx) => engine.addIncidentNote(s, id, text, identity().username, ctx)).incident),
    recommendations: (id) => call('soc.incidents', () => engine.incidentRecommendations(engine.findIncident(demoState(), id, demoCtx()))),
    executeStep: (id, playbookId, stepId) =>
      call('soc.incidents', () => updateDemo((s, ctx) => engine.executePlaybookStep(s, id, playbookId, stepId, identity().username, ctx)).incident),
    rules: () => call('detection.read', () => RULES.map(toRuleResponse)),
    matches: (correlationId) => call('detection.read', () => engine.visibleMatches(demoState(), now(), correlationId)),
    assessments: (correlationId) => call('detection.read', () => engine.visibleAssessments(demoState(), now(), correlationId)),
    scenarios: () => call('lab.run', () => SCENARIOS),
    characters: () => call('lab.run', () => CHARACTERS.map(toCharacterResponse)),
    startRun: (request) => call('lab.run', () => updateDemo((s, ctx) => engine.simulateRun(s, request, ctx)).run),
    run: (runId) =>
      call('lab.run', () => {
        const found = demoState().runs.find((r) => r.runId === runId);
        if (!found) throw engine.demoError(demoCtx(), 'not_found', 404);
        return engine.viewRun(found, demoState().events, now());
      }),
    runEvents: (correlationId) => call('lab.run', () => engine.runEvents(demoState(), correlationId, now())),
    classify: (fields) => call('dataprotection.use', () => engine.classify(fields)),
    detokenize: async (request) => {
      await delay();
      guard('dataprotection.use');
      const { response, error } = updateDemo((s, ctx) => engine.detokenize(s, request, identity().username, identity().role, ctx));
      if (error) throw error;
      return response as DetokenizeResponse;
    },
    detokenizations: (limit) => call('dataprotection.audit', () => engine.listDetokenizations(demoState(), limit)),
    knownTokens: () =>
      call(null, () =>
        Object.entries(demoState().vault)
          .map(([token, entry]) => ({ token, type: entry.type }))
          .reverse(),
      ),
  };
}

/** Gateway da sessao atual (troca sozinho ao entrar/sair ou mudar o perfil de demonstracao). */
export function useGateway(): DataGateway {
  const { mode, live, demoRole } = useSession();
  return useMemo(() => {
    const client = liveClient();
    if (mode === 'LIVE' && live && client) return liveGateway(client);
    return demoGateway(() => ({ username: syntheticUsername(demoRole), role: demoRole }));
  }, [mode, live, demoRole]);
}
