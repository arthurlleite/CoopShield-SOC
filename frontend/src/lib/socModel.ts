import type {
  AlertPriority,
  AlertStatus,
  IncidentClassification,
  IncidentStatus,
  PlaybookStepResponse,
  ResponsePhase,
  Role,
  Severity,
} from './api/types';
import { RESPONSE_PHASES } from './api/types';

/**
 * Regras de dominio espelhadas do backend (ADR-017 e SecurityConfig), puras e sem
 * dependencia de React: usadas pela UI para habilitar acoes e pelo motor de demonstracao
 * para responder exatamente como a API.
 */

// ---------- Maquina de estados do alerta (AlertStatus.java) ----------

export const ALERT_TRANSITIONS: Record<AlertStatus, AlertStatus[]> = {
  NEW: ['ACKNOWLEDGED'],
  ACKNOWLEDGED: ['IN_TRIAGE', 'ESCALATED', 'FALSE_POSITIVE'],
  IN_TRIAGE: ['ESCALATED', 'RESOLVED', 'FALSE_POSITIVE'],
  ESCALATED: ['RESOLVED'],
  RESOLVED: ['IN_TRIAGE'],
  FALSE_POSITIVE: ['IN_TRIAGE'],
};

const ALERT_ORDER: AlertStatus[] = ['NEW', 'ACKNOWLEDGED', 'IN_TRIAGE', 'ESCALATED', 'RESOLVED', 'FALSE_POSITIVE'];

export const canAlertTransition = (from: AlertStatus, to: AlertStatus) => ALERT_TRANSITIONS[from].includes(to);

/** Transicao manual: nunca entra nem sai de ESCALATED (isso pertence ao fluxo de incidente). */
export const canAlertTransitionManually = (from: AlertStatus, to: AlertStatus) =>
  from !== 'ESCALATED' && to !== 'ESCALATED' && canAlertTransition(from, to);

/** Equivale a allowedTransitions da AlertResponse (ordem do enum). */
export const alertManualTargets = (from: AlertStatus): AlertStatus[] =>
  ALERT_ORDER.filter((to) => canAlertTransitionManually(from, to));

export const isAlertActive = (s: AlertStatus) => s === 'NEW' || s === 'ACKNOWLEDGED' || s === 'IN_TRIAGE';
export const isAlertClosed = (s: AlertStatus) => s === 'RESOLVED' || s === 'FALSE_POSITIVE';

/** Encerrar (RESOLVED/FALSE_POSITIVE) ou reabrir exige justificativa. */
export const alertRequiresReason = (from: AlertStatus, to: AlertStatus) =>
  isAlertClosed(to) || (isAlertClosed(from) && to === 'IN_TRIAGE');

/** Promocao a incidente: apenas alertas ACKNOWLEDGED ou IN_TRIAGE. */
export const isAlertPromotable = (s: AlertStatus) => s === 'ACKNOWLEDGED' || s === 'IN_TRIAGE';

/** AlertPriority.fromScore: P1 80-100, P2 60-79, P3 40-59, P4 0-39. */
export function priorityFromScore(score: number): AlertPriority {
  if (score >= 80) return 'P1';
  if (score >= 60) return 'P2';
  if (score >= 40) return 'P3';
  return 'P4';
}

// ---------- Ciclo de vida do incidente (IncidentStatus.java / Incident.java) ----------

export const INCIDENT_TRANSITIONS: Record<IncidentStatus, IncidentStatus[]> = {
  OPEN: ['INVESTIGATING'],
  INVESTIGATING: ['CONTAINED', 'CLOSED'],
  CONTAINED: ['ERADICATED'],
  ERADICATED: ['RECOVERED'],
  RECOVERED: ['CLOSED'],
  CLOSED: [],
};

export const canIncidentTransition = (from: IncidentStatus, to: IncidentStatus) => INCIDENT_TRANSITIONS[from].includes(to);
export const isIncidentOpen = (s: IncidentStatus) => s !== 'CLOSED';
/** Passos de playbook so podem ser executados de INVESTIGATING a RECOVERED. */
export const acceptsResponseActions = (s: IncidentStatus) =>
  s === 'INVESTIGATING' || s === 'CONTAINED' || s === 'ERADICATED' || s === 'RECOVERED';

/**
 * Classificacoes aceitas ao encerrar a partir de cada estado: verdadeiro positivo so
 * depois de contencao, erradicacao e recuperacao; falso/benigno direto da investigacao.
 */
export function closingClassifications(from: IncidentStatus): IncidentClassification[] {
  if (from === 'INVESTIGATING') return ['FALSE_POSITIVE', 'BENIGN_POSITIVE'];
  if (from === 'RECOVERED') return ['TRUE_POSITIVE'];
  return [];
}

/** Encerrar incidente CRITICAL exige SOC_MANAGER (403 closure_requires_manager). */
export const canCloseIncident = (role: Role, severity: Severity) => severity !== 'CRITICAL' || role === 'SOC_MANAGER';

const SEVERITY_RANK: Record<Severity, number> = { LOW: 0, MEDIUM: 1, HIGH: 2, CRITICAL: 3 };
export const maxSeverity = (list: Severity[]): Severity =>
  list.reduce<Severity>((acc, s) => (SEVERITY_RANK[s] > SEVERITY_RANK[acc] ? s : acc), 'LOW');
export const compareSeverity = (a: Severity, b: Severity) => SEVERITY_RANK[a] - SEVERITY_RANK[b];

// ---------- Playbooks ----------

/** Agrupa os passos pela fase NIST SP 800-61, na ordem do ciclo. */
export function groupStepsByPhase<T extends Pick<PlaybookStepResponse, 'phase' | 'order'>>(steps: T[]): { phase: ResponsePhase; steps: T[] }[] {
  return RESPONSE_PHASES.map((phase) => ({
    phase,
    steps: steps.filter((s) => s.phase === phase).sort((a, b) => a.order - b.order),
  })).filter((g) => g.steps.length > 0);
}

// ---------- Permissoes (SecurityConfig + docs/architecture/roles-permissions.md) ----------

export type Capability =
  | 'soc.metrics'
  | 'soc.alerts'
  | 'soc.incidents'
  | 'lab.run'
  | 'detection.read'
  | 'dataprotection.use'
  | 'dataprotection.audit';

const CAPABILITIES: Record<Capability, Role[]> = {
  'soc.metrics': ['SOC_ANALYST', 'SOC_MANAGER', 'AUDITOR'],
  'soc.alerts': ['SOC_ANALYST', 'SOC_MANAGER'],
  'soc.incidents': ['SOC_ANALYST', 'SOC_MANAGER'],
  'lab.run': ['SOC_ANALYST', 'SOC_MANAGER', 'EMPLOYEE', 'BRANCH_MANAGER', 'IT_ADMIN', 'AUDITOR'],
  'detection.read': ['SOC_ANALYST', 'SOC_MANAGER', 'EMPLOYEE', 'BRANCH_MANAGER', 'IT_ADMIN', 'AUDITOR'],
  'dataprotection.use': ['SOC_ANALYST', 'SOC_MANAGER', 'AUDITOR'],
  'dataprotection.audit': ['AUDITOR', 'SOC_MANAGER'],
};

export const can = (role: Role, capability: Capability) => CAPABILITIES[capability].includes(role);
export const rolesFor = (capability: Capability) => CAPABILITIES[capability];
