/**
 * Tipos espelhando exatamente os DTOs (records Java) da API REST do backend.
 * Instantes chegam como string ISO-8601; enums chegam pelo nome.
 */

export type Role = 'SOC_ANALYST' | 'SOC_MANAGER' | 'EMPLOYEE' | 'BRANCH_MANAGER' | 'IT_ADMIN' | 'AUDITOR';
export const ROLES: Role[] = ['SOC_ANALYST', 'SOC_MANAGER', 'AUDITOR', 'EMPLOYEE', 'BRANCH_MANAGER', 'IT_ADMIN'];

export type Severity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export const SEVERITIES: Severity[] = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'];

// ---------- identity / app ----------

/** identity: TokenResponse */
export interface TokenResponse {
  accessToken: string;
  accessTokenExpiresAt: string;
  refreshToken: string;
  refreshTokenExpiresAt: string;
}

/** app: MeController.MeResponse */
export interface MeResponse {
  userId: string;
  username: string;
  role: Role;
}

/** Corpo de erro generico ({error, message}) usado pelos modulos; campos extras sao opcionais. */
export interface ApiErrorBody {
  error?: string;
  message?: string;
  requestId?: string | null;
  violations?: string[];
}

// ---------- simulation ----------

export interface ScenarioResponse {
  id: string;
  name: string;
  description: string;
  defaultEventCount: number;
}

export interface CharacterResponse {
  id: string;
  displayName: string;
  role: string;
  unit: string;
}

export type RunStatus = 'RUNNING' | 'COMPLETED' | 'FAILED';

export interface RunResponse {
  runId: string;
  scenarioId: string;
  characterId: string;
  correlationId: string;
  requestedEventCount: number;
  publishedEventCount: number;
  status: RunStatus;
  startedAt: string;
  completedAt: string | null;
}

export interface StartRunRequest {
  scenarioId: string;
  characterId: string;
  eventCount?: number;
}

// ---------- detection / risk ----------

export interface DetectionRuleResponse {
  id: string;
  name: string;
  description: string;
  enabled: boolean;
  eventTypes: string[];
  severity: Severity;
  baseRiskScore: number;
  mitreTactic: string;
  mitreTechnique: string;
  recommendedPlaybook: string;
  version: string;
}

export interface DetectionMatchResponse {
  matchId: string;
  ruleId: string;
  ruleName: string;
  actorUserId: string;
  observedValue: number;
  threshold: number;
  evidenceEventIds: string[];
  severity: Severity;
  riskScore: number;
  mitreTactic: string;
  mitreTechnique: string;
  recommendedPlaybook: string;
  correlationId: string;
  detectedAt: string;
}

export interface RiskFactorResponse {
  name: string;
  points: number;
  detail: string;
}

export interface RiskAssessmentResponse {
  assessmentId: string;
  matchId: string;
  ruleId: string;
  ruleName: string;
  actorUserId: string;
  correlationId: string;
  severity: Severity;
  mitreTactic: string;
  score: number;
  factors: RiskFactorResponse[];
  computedAt: string;
}

// ---------- alert ----------

export type AlertStatus = 'NEW' | 'ACKNOWLEDGED' | 'IN_TRIAGE' | 'ESCALATED' | 'RESOLVED' | 'FALSE_POSITIVE';
export const ALERT_STATUSES: AlertStatus[] = ['NEW', 'ACKNOWLEDGED', 'IN_TRIAGE', 'ESCALATED', 'RESOLVED', 'FALSE_POSITIVE'];
export type AlertPriority = 'P1' | 'P2' | 'P3' | 'P4';

export interface AlertTransitionResponse {
  fromStatus: AlertStatus;
  toStatus: AlertStatus;
  actor: string;
  at: string;
  reason: string | null;
}

export interface AlertResponse {
  alertId: string;
  assessmentId: string;
  matchId: string;
  ruleId: string;
  ruleName: string;
  actorUserId: string;
  correlationId: string;
  severity: Severity;
  priority: AlertPriority;
  status: AlertStatus;
  mitreTactic: string;
  mitreTechnique: string;
  riskScore: number;
  riskFactors: RiskFactorResponse[];
  evidenceEventIds: string[];
  recommendedPlaybookId: string | null;
  assignee: string | null;
  incidentId: string | null;
  detectedAt: string;
  createdAt: string;
  acknowledgedAt: string | null;
  resolvedAt: string | null;
  updatedAt: string;
  history: AlertTransitionResponse[];
  allowedTransitions: AlertStatus[];
}

export interface AlertTransitionRequest {
  targetStatus: AlertStatus;
  reason?: string;
}

// ---------- incident ----------

export type IncidentStatus = 'OPEN' | 'INVESTIGATING' | 'CONTAINED' | 'ERADICATED' | 'RECOVERED' | 'CLOSED';
export const INCIDENT_STATUSES: IncidentStatus[] = ['OPEN', 'INVESTIGATING', 'CONTAINED', 'ERADICATED', 'RECOVERED', 'CLOSED'];
export type IncidentClassification = 'TRUE_POSITIVE' | 'FALSE_POSITIVE' | 'BENIGN_POSITIVE';
export type TimelineEntryType = 'CREATED' | 'STATUS_CHANGED' | 'ASSIGNED' | 'NOTE' | 'EVIDENCE_ADDED' | 'PLAYBOOK_STEP_EXECUTED';
export type EvidenceType = 'ALERT' | 'SECURITY_EVENT' | 'ANALYST_ARTIFACT';

export interface EvidenceResponse {
  evidenceId: string;
  type: EvidenceType;
  reference: string;
  description: string;
  addedBy: string;
  addedAt: string;
}

export interface TimelineEntryResponse {
  entryId: string;
  type: TimelineEntryType;
  actor: string;
  at: string;
  message: string;
}

export interface PlaybookExecutionResponse {
  executionId: string;
  playbookId: string;
  stepId: string;
  stepTitle: string;
  phase: ResponsePhase;
  actionType: string;
  automated: boolean;
  simulated: boolean;
  outcome: string;
  executedBy: string;
  executedAt: string;
}

export interface IncidentResponse {
  incidentId: string;
  title: string;
  severity: Severity;
  status: IncidentStatus;
  classification: IncidentClassification | null;
  resolutionSummary: string | null;
  alertIds: string[];
  ruleIds: string[];
  affectedUserIds: string[];
  correlationIds: string[];
  assignee: string | null;
  recommendedPlaybookId: string | null;
  evidence: EvidenceResponse[];
  timeline: TimelineEntryResponse[];
  playbookExecutions: PlaybookExecutionResponse[];
  createdBy: string;
  createdAt: string;
  updatedAt: string;
  containedAt: string | null;
  closedAt: string | null;
  allowedTransitions: IncidentStatus[];
}

export interface CreateIncidentRequest {
  alertIds: string[];
  title?: string;
  assignee?: string;
}

export interface IncidentTransitionRequest {
  targetStatus: IncidentStatus;
  reason?: string;
  classification?: IncidentClassification;
  resolutionSummary?: string;
}

// ---------- playbook ----------

export type ResponsePhase = 'PREPARATION' | 'DETECTION_AND_ANALYSIS' | 'CONTAINMENT' | 'ERADICATION' | 'RECOVERY' | 'POST_INCIDENT';
export const RESPONSE_PHASES: ResponsePhase[] = ['PREPARATION', 'DETECTION_AND_ANALYSIS', 'CONTAINMENT', 'ERADICATION', 'RECOVERY', 'POST_INCIDENT'];

export interface PlaybookStepResponse {
  stepId: string;
  order: number;
  phase: ResponsePhase;
  actionType: string;
  automated: boolean;
  title: string;
  description: string;
}

export interface PlaybookResponse {
  playbookId: string;
  name: string;
  description: string;
  scenario: string;
  version: string;
  mitreTechniques: string[];
  applicableRuleIds: string[];
  steps: PlaybookStepResponse[];
}

/** incident: IncidentPlaybookRecommendationResponse */
export interface IncidentPlaybookRecommendation {
  rank: number;
  playbookId: string;
  name: string;
  description: string;
  mitreTechniques: string[];
  matchedRuleIds: string[];
  hintCount: number;
  rationale: string;
  steps: (PlaybookStepResponse & { executed: boolean })[];
}

// ---------- metrics ----------

export interface TimeMetricResponse {
  averageSeconds: number | null;
  medianSeconds: number | null;
  sampleSize: number;
}

/** incident: SocMetricsResponse (tempos em segundos). */
export interface SocMetricsResponse {
  generatedAt: string;
  activeAlerts: number;
  activeAlertsByStatus: Record<string, number>;
  activeAlertsBySeverity: Record<string, number>;
  alertsByStatus: Record<string, number>;
  openIncidents: number;
  openIncidentsBySeverity: Record<string, number>;
  incidentsByStatus: Record<string, number>;
  criticalOpenIncidents: number;
  mttd: TimeMetricResponse;
  mtta: TimeMetricResponse;
  mttr: TimeMetricResponse;
}

// ---------- data protection ----------

export type DataClassification = 'PUBLIC' | 'INTERNAL' | 'SENSITIVE' | 'RESTRICTED';
export type SensitiveDataType =
  | 'CPF'
  | 'CNPJ'
  | 'EMAIL'
  | 'PHONE'
  | 'PAYMENT_CARD'
  | 'BANK_ACCOUNT'
  | 'BANK_BRANCH'
  | 'PIX_KEY'
  | 'PERSON_NAME'
  | 'IP_ADDRESS';

export interface ClassifiedField {
  path: string;
  type: SensitiveDataType;
  detectedBy: 'FIELD_NAME' | 'VALUE_PATTERN';
  rule: string;
  classification: DataClassification;
  maskedValue: string;
}

export interface ClassifyResponse {
  dataClassification: DataClassification;
  sensitiveFields: ClassifiedField[];
}

export interface DetokenizeRequest {
  token: string;
  justification: string;
  correlationId?: string;
}

export interface DetokenizeResponse {
  requestId: string;
  token: string;
  type: SensitiveDataType;
  value: string;
  maskedValue: string;
  grantedAt: string;
}

export type DetokenizationDenialReason =
  | 'ROLE_NOT_ALLOWED'
  | 'INVALID_JUSTIFICATION'
  | 'INVALID_TOKEN'
  | 'INVALID_CORRELATION_ID'
  | 'RATE_LIMITED'
  | 'TOKEN_NOT_FOUND'
  | 'INTEGRITY_FAILURE';

export interface DetokenizationRecordResponse {
  requestId: string;
  actor: string;
  actorRole: string;
  token: string;
  tokenType: SensitiveDataType | null;
  justification: string | null;
  correlationId: string | null;
  outcome: 'GRANTED' | 'DENIED';
  reason: DetokenizationDenialReason | null;
  requestedAt: string;
}
