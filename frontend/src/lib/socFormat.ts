import type {
  AlertStatus,
  DataClassification,
  DetokenizationDenialReason,
  IncidentClassification,
  IncidentStatus,
  ResponsePhase,
  Role,
  SensitiveDataType,
  TimelineEntryType,
} from './api/types';

/** Rotulos e formatadores em portugues para os enums da API (puros). */

export const ROLE_LABEL: Record<Role, string> = {
  SOC_ANALYST: 'Analista de SOC',
  SOC_MANAGER: 'Gerente de SOC',
  AUDITOR: 'Auditora',
  EMPLOYEE: 'Atendente',
  BRANCH_MANAGER: 'Gerente de unidade',
  IT_ADMIN: 'Administradora de TI',
};

/** Personagem sintetico de cada perfil (o mesmo catalogo do simulador). */
export const ROLE_PERSONA: Record<Role, string> = {
  SOC_ANALYST: 'Ana Beatriz',
  SOC_MANAGER: 'Carlos Eduardo',
  AUDITOR: 'Patricia Gomes',
  EMPLOYEE: 'Fernanda Lima',
  BRANCH_MANAGER: 'Roberto Nogueira',
  IT_ADMIN: 'Marina Souza',
};

export interface StatusMeta {
  label: string;
  icon: string;
  /** Acao no botao que leva a este estado. */
  verb: string;
}

export const ALERT_STATUS_META: Record<AlertStatus, StatusMeta> = {
  NEW: { label: 'Novo', icon: '✦', verb: 'Reabrir' },
  ACKNOWLEDGED: { label: 'Reconhecido', icon: '◉', verb: 'Reconhecer' },
  IN_TRIAGE: { label: 'Em triagem', icon: '◐', verb: 'Iniciar triagem' },
  ESCALATED: { label: 'Escalado', icon: '⇪', verb: 'Escalar' },
  RESOLVED: { label: 'Resolvido', icon: '✓', verb: 'Resolver' },
  FALSE_POSITIVE: { label: 'Falso positivo', icon: '⊘', verb: 'Marcar falso positivo' },
};

export const INCIDENT_STATUS_META: Record<IncidentStatus, StatusMeta> = {
  OPEN: { label: 'Aberto', icon: '✦', verb: 'Reabrir' },
  INVESTIGATING: { label: 'Em investigação', icon: '⌕', verb: 'Iniciar investigação' },
  CONTAINED: { label: 'Contido', icon: '▣', verb: 'Marcar como contido' },
  ERADICATED: { label: 'Erradicado', icon: '✕', verb: 'Marcar como erradicado' },
  RECOVERED: { label: 'Recuperado', icon: '↺', verb: 'Marcar como recuperado' },
  CLOSED: { label: 'Encerrado', icon: '✓', verb: 'Encerrar incidente' },
};

export const CLASSIFICATION_LABEL: Record<IncidentClassification, string> = {
  TRUE_POSITIVE: 'Verdadeiro positivo',
  FALSE_POSITIVE: 'Falso positivo',
  BENIGN_POSITIVE: 'Positivo benigno (atividade autorizada)',
};

export const PHASE_LABEL: Record<ResponsePhase, string> = {
  PREPARATION: 'Preparação',
  DETECTION_AND_ANALYSIS: 'Detecção e análise',
  CONTAINMENT: 'Contenção',
  ERADICATION: 'Erradicação',
  RECOVERY: 'Recuperação',
  POST_INCIDENT: 'Pós-incidente',
};

export const ACTION_TYPE_LABEL: Record<string, string> = {
  BLOCK_ACCOUNT: 'Bloquear conta',
  REVOKE_SESSIONS: 'Revogar sessões',
  FORCE_CREDENTIAL_RESET: 'Redefinir credenciais',
  ISOLATE_DEVICE: 'Isolar dispositivo',
  REVOKE_PRIVILEGES: 'Revogar privilégios',
  SUSPEND_DATA_EXPORT: 'Suspender exportações',
  BLOCK_NETWORK_SOURCE: 'Bloquear origem de rede',
  COLLECT_EVIDENCE: 'Coletar evidências',
  NOTIFY_STAKEHOLDERS: 'Notificar partes interessadas',
  MANUAL_CHECKLIST: 'Checklist manual',
};

export const TIMELINE_LABEL: Record<TimelineEntryType, { label: string; icon: string }> = {
  CREATED: { label: 'Abertura', icon: '✦' },
  STATUS_CHANGED: { label: 'Status', icon: '→' },
  ASSIGNED: { label: 'Responsável', icon: '◎' },
  NOTE: { label: 'Nota', icon: '✎' },
  EVIDENCE_ADDED: { label: 'Evidência', icon: '⊞' },
  PLAYBOOK_STEP_EXECUTED: { label: 'Playbook', icon: '▶' },
};

export const RISK_FACTOR_LABEL: Record<string, string> = {
  SEVERITY: 'Severidade da regra',
  MITRE_TACTIC: 'Tática MITRE ATT&CK',
  VOLUME_EXCEEDANCE: 'Volume acima do limite',
  ACTOR_RECURRENCE: 'Recorrência do ator (24 h)',
};

export const DATA_TYPE_LABEL: Record<SensitiveDataType, string> = {
  CPF: 'CPF',
  CNPJ: 'CNPJ',
  EMAIL: 'E-mail',
  PHONE: 'Telefone',
  PAYMENT_CARD: 'Cartão de pagamento',
  BANK_ACCOUNT: 'Conta bancária',
  BANK_BRANCH: 'Agência',
  PIX_KEY: 'Chave PIX',
  PERSON_NAME: 'Nome de pessoa',
  IP_ADDRESS: 'Endereço IP',
};

export const CLASSIFICATION_LEVEL_META: Record<DataClassification, { label: string; icon: string; color: string }> = {
  PUBLIC: { label: 'Público', icon: '○', color: 'var(--status-good)' },
  INTERNAL: { label: 'Interno', icon: '●', color: 'var(--accent-2)' },
  SENSITIVE: { label: 'Sensível', icon: '▲', color: 'var(--status-warning)' },
  RESTRICTED: { label: 'Restrito', icon: '◆', color: 'var(--status-critical)' },
};

export const DENIAL_LABEL: Record<DetokenizationDenialReason, string> = {
  ROLE_NOT_ALLOWED: 'Perfil sem permissão',
  INVALID_JUSTIFICATION: 'Justificativa inválida',
  INVALID_TOKEN: 'Token malformado',
  INVALID_CORRELATION_ID: 'correlationId inválido',
  RATE_LIMITED: 'Limite por hora atingido',
  TOKEN_NOT_FOUND: 'Token inexistente',
  INTEGRITY_FAILURE: 'Falha de integridade',
};

export const SCENARIO_ICON: Record<string, string> = {
  normal: '○',
  'account-compromised': '⚿',
  'privilege-abuse': '⇧',
  'mass-query': '≣',
  'atypical-export': '⇲',
  'pii-exposed': '◈',
  'admin-change': '⚙',
  'api-anomaly': '⌁',
  'atypical-auth': '☾',
  'unknown-device': '⌧',
  'failures-then-success': '↯',
  'unauthorized-endpoint': '⊘',
};

/** Duracao em segundos de forma compacta: "45 s", "3 min 20 s", "2 h 05 min", "3 d 4 h". */
export function formatDuration(seconds: number | null | undefined): string {
  if (seconds == null) return '—';
  const s = Math.max(0, Math.round(seconds));
  if (s < 60) return `${s} s`;
  const minutes = Math.floor(s / 60);
  if (minutes < 60) {
    const rest = s % 60;
    return rest ? `${minutes} min ${rest} s` : `${minutes} min`;
  }
  const hours = Math.floor(minutes / 60);
  if (hours < 24) return `${hours} h ${String(minutes % 60).padStart(2, '0')} min`;
  const days = Math.floor(hours / 24);
  return hours % 24 ? `${days} d ${hours % 24} h` : `${days} d`;
}

/** Identificador encurtado para exibicao: "3f2a9c1e…". */
export const shortId = (id: string) => (id.length > 12 ? `${id.slice(0, 8)}…` : id);

/** Contagem por chave, ordenada da maior para a menor (top-N). */
export function topCounts<T>(items: T[], key: (item: T) => string, limit = 6): { key: string; value: number }[] {
  const counts = new Map<string, number>();
  for (const item of items) counts.set(key(item), (counts.get(key(item)) ?? 0) + 1);
  return [...counts.entries()]
    .map(([k, value]) => ({ key: k, value }))
    .sort((a, b) => b.value - a.value || a.key.localeCompare(b.key))
    .slice(0, limit);
}

/** Histograma de pontuacoes 0-100 em faixas de 10 (a ultima inclui o 100). */
export function scoreHistogram(scores: number[]): { from: number; to: number; count: number }[] {
  const bins = Array.from({ length: 10 }, (_, i) => ({ from: i * 10, to: i * 10 + 9, count: 0 }));
  bins[9].to = 100;
  for (const score of scores) bins[Math.min(9, Math.max(0, Math.floor(score / 10)))].count++;
  return bins;
}

/** "Tática - Técnica": "T1110 - Brute Force" -> "T1110". */
export const techniqueId = (technique: string) => technique.split(' - ')[0];
