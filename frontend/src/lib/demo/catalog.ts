import type { CharacterResponse, DetectionRuleResponse, PlaybookResponse, ScenarioResponse } from '../api/types';
import playbooksJson from './fixtures/playbooks.json';
import rulesJson from './fixtures/rules.json';

/**
 * Catalogos estaticos da demonstracao, com o mesmo formato (e o mesmo texto) que a API
 * devolve: os 12 cenarios e 6 personagens do simulador (Scenario.java, Characters.java),
 * as 15 regras YAML de backend/detection e os 7 playbooks YAML de backend/playbook
 * (convertidos para JSON em src/lib/demo/fixtures).
 */

export const SCENARIOS: ScenarioResponse[] = [
  { id: 'normal', name: 'Atividade normal', description: 'Login bem-sucedido seguido de consultas e logout, em dispositivo conhecido.', defaultEventCount: 3 },
  {
    id: 'account-compromised',
    name: 'Conta possivelmente comprometida',
    description: 'Várias falhas de login seguidas de sucesso, em dispositivo desconhecido - jornada de referência da Fase 0.',
    defaultEventCount: 6,
  },
  { id: 'privilege-abuse', name: 'Abuso de privilégio', description: 'Ações de exportação/consulta fora do padrão esperado para o perfil do ator.', defaultEventCount: 3 },
  { id: 'mass-query', name: 'Consulta massiva', description: 'Grande volume de consultas a registros fictícios em curto intervalo.', defaultEventCount: 20 },
  { id: 'atypical-export', name: 'Exportação atípica', description: 'Exportação de dados fictícios em volume ou padrão fora do esperado.', defaultEventCount: 3 },
  { id: 'pii-exposed', name: 'Dado sensível exposto', description: 'Detecção de dado classificado como sensível em texto puro (violação de política).', defaultEventCount: 2 },
  { id: 'admin-change', name: 'Alteração administrativa', description: 'Criação de conta ou alteração de permissão de usuário fictício.', defaultEventCount: 2 },
  { id: 'api-anomaly', name: 'Anomalia de API', description: 'Pico de respostas de erro (401/403/5xx) em endpoint monitorado.', defaultEventCount: 8 },
  { id: 'atypical-auth', name: 'Autenticação atípica', description: 'Login em horário ou região fora do padrão habitual do ator.', defaultEventCount: 2 },
  { id: 'unknown-device', name: 'Dispositivo desconhecido', description: 'Login bem-sucedido a partir de um dispositivo não reconhecido na linha de base.', defaultEventCount: 2 },
  {
    id: 'failures-then-success',
    name: 'Falhas seguidas de sucesso',
    description: 'Tentativas de login falhas seguidas de sucesso, em dispositivo conhecido (sem troca de dispositivo).',
    defaultEventCount: 4,
  },
  { id: 'unauthorized-endpoint', name: 'Endpoint não autorizado', description: 'Tentativas de acesso negadas a um recurso fora do perfil do ator.', defaultEventCount: 2 },
];

export interface DemoCharacter extends CharacterResponse {
  /** Nao vem na API (CharacterResponse), mas o simulador usa como ator dos eventos. */
  userId: string;
}

export const CHARACTERS: DemoCharacter[] = [
  { id: 'ana-beatriz', displayName: 'Ana Beatriz (Analista de SOC)', role: 'SOC_ANALYST', unit: 'synthetic-soc-hq', userId: 'synthetic-soc-analyst-01' },
  { id: 'carlos-eduardo', displayName: 'Carlos Eduardo (Gerente de SOC)', role: 'SOC_MANAGER', unit: 'synthetic-soc-hq', userId: 'synthetic-soc-manager-01' },
  { id: 'fernanda-lima', displayName: 'Fernanda Lima (Atendente)', role: 'EMPLOYEE', unit: 'synthetic-branch-001', userId: 'synthetic-employee-01' },
  {
    id: 'roberto-nogueira',
    displayName: 'Roberto Nogueira (Gerente de Unidade)',
    role: 'BRANCH_MANAGER',
    unit: 'synthetic-branch-002',
    userId: 'synthetic-branch-manager-01',
  },
  { id: 'marina-souza', displayName: 'Marina Souza (Administradora de TI)', role: 'IT_ADMIN', unit: 'synthetic-it-hq', userId: 'synthetic-it-admin-01' },
  { id: 'patricia-gomes', displayName: 'Patrícia Gomes (Auditora)', role: 'AUDITOR', unit: 'synthetic-audit-hq', userId: 'synthetic-auditor-01' },
];

export const toCharacterResponse = ({ id, displayName, role, unit }: DemoCharacter): CharacterResponse => ({ id, displayName, role, unit });

/** Regra com os campos internos de avaliacao (nao expostos pela API). */
export interface RuleDefinition extends DetectionRuleResponse {
  evaluatorType: string;
  conditions: Record<string, string>;
  threshold: number;
  aggregationWindow: string;
}

export const RULES = rulesJson as unknown as RuleDefinition[];

export const toRuleResponse = (r: RuleDefinition): DetectionRuleResponse => ({
  id: r.id,
  name: r.name,
  description: r.description,
  enabled: r.enabled,
  eventTypes: r.eventTypes,
  severity: r.severity,
  baseRiskScore: r.baseRiskScore,
  mitreTactic: r.mitreTactic,
  mitreTechnique: r.mitreTechnique,
  recommendedPlaybook: r.recommendedPlaybook,
  version: r.version,
});

export const PLAYBOOKS = playbooksJson as unknown as PlaybookResponse[];

/** PlaybookActionType.simulatedEffect (null = checklist manual). */
export const SIMULATED_EFFECT: Record<string, string | null> = {
  BLOCK_ACCOUNT: 'Bloqueio temporário da conta sintética',
  REVOKE_SESSIONS: 'Revogação de todas as sessões e tokens ativos da conta sintética',
  FORCE_CREDENTIAL_RESET: 'Redefinição obrigatória de credenciais no próximo acesso',
  ISOLATE_DEVICE: 'Isolamento de rede do dispositivo sintético',
  REVOKE_PRIVILEGES: 'Revogação das permissões elevadas concedidas',
  SUSPEND_DATA_EXPORT: 'Suspensão das exportações de dados da conta sintética',
  BLOCK_NETWORK_SOURCE: 'Bloqueio da origem de rede (hash de IP) no perímetro',
  COLLECT_EVIDENCE: 'Coleta e preservação de evidências com cadeia de custódia',
  NOTIFY_STAKEHOLDERS: 'Notificação das partes interessadas (gestão, DPO, jurídico)',
  MANUAL_CHECKLIST: null,
};
