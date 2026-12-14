import { useEffect, useState } from 'react';

/** Tipos espelhando o JSON de LogAuditReport do modulo backend/logaudit. */
export type RiskLevel = 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW';
export type KriStatus = 'GREEN' | 'AMBER' | 'RED';

export interface GeoLocation {
  countryIso: string;
  city: string;
  latitude: number | null;
  longitude: number | null;
}

export interface Evidence {
  reference: string;
  timestamp: string;
  summary: string;
}

export interface Finding {
  id: string;
  detectorId: string;
  title: string;
  category: string;
  description: string;
  likelihood: number;
  impact: number;
  mitreTechnique: string;
  mitreTactic: string;
  killChainPhase: string;
  isoControls: string[];
  nistCsf: string[];
  affectedUsers: string[];
  affectedIps: string[];
  affectedAssets: string[];
  firstSeen: string;
  lastSeen: string;
  evidenceCount: number;
  evidence: Evidence[];
  recommendation: string;
  falsePositiveNotes: string;
  riskScore: number;
  riskLevel: RiskLevel;
}

export interface Kri {
  id: string;
  name: string;
  description: string;
  value: number;
  unit: string;
  amberThreshold: number;
  redThreshold: number;
  higherIsWorse: boolean;
  status: KriStatus;
  isoControl: string;
}

export interface ActionItem {
  id: string;
  findingId: string;
  priority: RiskLevel;
  what: string;
  why: string;
  who: string;
  where: string;
  when: string;
  how: string;
  howMuch: string;
  status: string;
}

export interface TimelineEntry {
  timestamp: string;
  findingId: string;
  level: RiskLevel;
  killChainPhase: string;
  summary: string;
}

export interface UserActivity {
  userName: string;
  userId: string | null;
  successfulLogins: number;
  failedLogins: number;
  offHoursLogins: number;
  sourceIps: string[];
  macAddresses: string[];
  locations: string[];
  firstSeen: string;
  lastSeen: string;
  findingCount: number;
}

export interface KeyCount {
  key: string;
  value: number;
}

export interface NetworkSummary {
  allowedConnections: number;
  deniedConnections: number;
  transports: KeyCount[];
  topDestinationPorts: KeyCount[];
  topDeniedSources: KeyCount[];
  vlans: KeyCount[];
  topOutboundBytesBySource: KeyCount[];
}

export interface LogRecord {
  timestamp: string;
  sourceName: string;
  lineNumber: number;
  sourceType: 'FIREWALL' | 'AUTHENTICATION' | 'NETWORK_FLOW' | 'DHCP';
  observerHost: string | null;
  action: string;
  outcome: 'SUCCESS' | 'FAILURE' | 'UNKNOWN';
  userName: string | null;
  userId: string | null;
  targetUserName: string | null;
  sessionId: string | null;
  sourceIp: string | null;
  sourcePort: number | null;
  sourceMac: string | null;
  destinationIp: string | null;
  destinationPort: number | null;
  transport: string | null;
  tcpFlags: string | null;
  vlanId: number | null;
  bytesOut: number | null;
  geo: GeoLocation | null;
  hostName: string | null;
  message: string | null;
}

export interface SourceSummary {
  name: string;
  detectedFormat: string;
  totalLines: number;
  parsedRecords: number;
  parseErrors: number;
}

export interface ControlCoverage {
  control: string;
  findingCount: number;
  findingIds: string[];
}

export interface LogAuditReport {
  reportId: string;
  title: string;
  generatedAt: string;
  generatedBy: string;
  trigger: string;
  periodStart: string;
  periodEnd: string;
  timezone: string;
  sources: SourceSummary[];
  totalLines: number;
  parsedRecords: number;
  parseErrors: number;
  assetsInInventory: number;
  overallRiskScore: number;
  overallRiskLevel: RiskLevel;
  executiveSummary: string[];
  findings: Finding[];
  riskMatrix: number[][];
  kris: Kri[];
  actionPlan: ActionItem[];
  timeline: TimelineEntry[];
  userActivity: UserActivity[];
  networkSummary: NetworkSummary;
  controlCoverage: ControlCoverage[];
  records: LogRecord[];
}

export const REPORT_URL = `${import.meta.env.BASE_URL}data/log-audit-report.json`;
export const REPORT_HTML_URL = `${import.meta.env.BASE_URL}samples/log-audit-report.html`;

type State =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'ready'; report: LogAuditReport };

let cache: Promise<LogAuditReport> | null = null;

function loadReport(): Promise<LogAuditReport> {
  cache ??= fetch(REPORT_URL).then((response) => {
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    return response.json() as Promise<LogAuditReport>;
  });
  cache.catch(() => {
    cache = null;
  });
  return cache;
}

/** Carrega (uma unica vez por sessao) o relatorio de exemplo gerado pelo backend. */
export function useReport(): State {
  const [state, setState] = useState<State>({ status: 'loading' });
  useEffect(() => {
    let alive = true;
    loadReport()
      .then((report) => alive && setState({ status: 'ready', report }))
      .catch((error: unknown) =>
        alive && setState({ status: 'error', message: error instanceof Error ? error.message : String(error) }),
      );
    return () => {
      alive = false;
    };
  }, []);
  return state;
}
