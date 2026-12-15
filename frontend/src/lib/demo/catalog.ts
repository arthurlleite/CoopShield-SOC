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
    description: 'Varias falhas de login seguidas de sucesso, em dispositivo desconhecido - jornada de referencia da Fase 0.',
    defaultEventCount: 6,
  },
  { id: 'privilege-abuse', name: 'Abuso de privilegio', description: 'Acoes de exportacao/consulta fora do padrao esperado para o perfil do ator.', defaultEventCount: 3 },
  { id: 'mass-query', name: 'Consulta massiva', description: 'Grande volume de consultas a registros ficticios em curto intervalo.', defaultEventCount: 20 },
  { id: 'atypical-export', name: 'Exportacao atipica', description: 'Exportacao de dados ficticios em volume ou padrao fora do esperado.', defaultEventCount: 3 },
  { id: 'pii-exposed', name: 'Dado sensivel exposto', description: 'Deteccao de dado classificado como sensivel em texto puro (violacao de politica).', defaultEventCount: 2 },
  { id: 'admin-change', name: 'Alteracao administrativa', description: 'Criacao de conta ou alteracao de permissao de usuario ficticio.', defaultEventCount: 2 },
  { id: 'api-anomaly', name: 'Anomalia de API', description: 'Pico de respostas de erro (401/403/5xx) em endpoint monitorado.', defaultEventCount: 8 },
  { id: 'atypical-auth', name: 'Autenticacao atipica', description: 'Login em horario ou regiao fora do padrao habitual do ator.', defaultEventCount: 2 },
  { id: 'unknown-device', name: 'Dispositivo desconhecido', description: 'Login bem-sucedido a partir de um dispositivo nao reconhecido na linha de base.', defaultEventCount: 2 },
  {
    id: 'failures-then-success',
    name: 'Falhas seguidas de sucesso',
    description: 'Tentativas de login falhas seguidas de sucesso, em dispositivo conhecido (sem troca de dispositivo).',
    defaultEventCount: 4,
  },
  { id: 'unauthorized-endpoint', name: 'Endpoint nao autorizado', description: 'Tentativas de acesso negadas a um recurso fora do perfil do ator.', defaultEventCount: 2 },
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
  { id: 'patricia-gomes', displayName: 'Patricia Gomes (Auditora)', role: 'AUDITOR', unit: 'synthetic-audit-hq', userId: 'synthetic-auditor-01' },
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
  BLOCK_ACCOUNT: 'Bloqueio temporario da conta sintetica',
  REVOKE_SESSIONS: 'Revogacao de todas as sessoes e tokens ativos da conta sintetica',
  FORCE_CREDENTIAL_RESET: 'Redefinicao obrigatoria de credenciais no proximo acesso',
  ISOLATE_DEVICE: 'Isolamento de rede do dispositivo sintetico',
  REVOKE_PRIVILEGES: 'Revogacao das permissoes elevadas concedidas',
  SUSPEND_DATA_EXPORT: 'Suspensao das exportacoes de dados da conta sintetica',
  BLOCK_NETWORK_SOURCE: 'Bloqueio da origem de rede (hash de IP) no perimetro',
  COLLECT_EVIDENCE: 'Coleta e preservacao de evidencias com cadeia de custodia',
  NOTIFY_STAKEHOLDERS: 'Notificacao das partes interessadas (gestao, DPO, juridico)',
  MANUAL_CHECKLIST: null,
};
