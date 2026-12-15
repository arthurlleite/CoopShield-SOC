import type { AlertStatus } from '../api/types';
import {
  addIncidentNote,
  createIncident,
  emptyState,
  executePlaybookStep,
  mulberry32,
  simulateRun,
  transitionAlert,
  transitionIncident,
  type Ctx,
  type DemoState,
} from './engine';

/**
 * Historico inicial da demonstracao: em vez de um JSON congelado com datas antigas, o
 * proprio motor executa um roteiro de turnos do SOC nas ultimas ~60 horas (relativas ao
 * momento da carga). Assim os dados ficam recentes, coerentes entre si (mesmos ids em
 * alertas, incidentes, deteccoes e avaliacoes) e sempre validos pelas maquinas de estado.
 */

const MIN = 60_000;
const HOUR = 60 * MIN;
const ANALYST = 'synthetic-soc-analyst-01';
const MANAGER = 'synthetic-soc-manager-01';

export function seedState(now: number, seed = 20261214): DemoState {
  const random = mulberry32(seed);
  const at = (offset: number): Ctx => ({ now: now + offset, random });
  let state = emptyState();

  const run = (offset: number, scenarioId: string, characterId: string, eventCount?: number) => {
    const result = simulateRun(state, { scenarioId, characterId, eventCount }, at(offset));
    state = result.state;
    return state.alerts.filter((a) => a.correlationId === result.run.correlationId).map((a) => a.alertId);
  };
  const move = (offset: number, alertId: string, target: AlertStatus, reason?: string, actor = ANALYST) => {
    state = transitionAlert(state, alertId, target, reason, actor, at(offset)).state;
  };
  const promote = (offset: number, alertIds: string[], assignee: string, title?: string) => {
    const result = createIncident(state, { alertIds, assignee, title }, ANALYST, at(offset));
    state = result.state;
    return result.incident.incidentId;
  };
  const incident = (offset: number, id: string, targetStatus: Parameters<typeof transitionIncident>[2]['targetStatus'], extra: Partial<Parameters<typeof transitionIncident>[2]> = {}, actor = ANALYST, role: 'SOC_ANALYST' | 'SOC_MANAGER' = 'SOC_ANALYST') => {
    state = transitionIncident(state, id, { targetStatus, ...extra }, actor, role, at(offset)).state;
  };
  const step = (offset: number, id: string, playbookId: string, stepId: string) => {
    state = executePlaybookStep(state, id, playbookId, stepId, ANALYST, at(offset)).state;
  };
  const note = (offset: number, id: string, text: string, actor = ANALYST) => {
    state = addIncidentNote(state, id, text, actor, at(offset)).state;
  };

  // 1) Conta comprometida da atendente Fernanda Lima: ciclo completo, verdadeiro positivo.
  {
    const t = -58 * HOUR;
    const [bruteForce, device] = run(t, 'account-compromised', 'fernanda-lima', 6);
    move(t + 4 * MIN, bruteForce, 'ACKNOWLEDGED');
    move(t + 5 * MIN, device, 'ACKNOWLEDGED');
    move(t + 9 * MIN, bruteForce, 'IN_TRIAGE');
    const id = promote(t + 14 * MIN, [bruteForce, device], ANALYST);
    const pb = 'playbook-conta-possivelmente-comprometida';
    incident(t + 16 * MIN, id, 'INVESTIGATING');
    step(t + 18 * MIN, id, pb, 'validar-contexto-do-acesso');
    step(t + 21 * MIN, id, pb, 'preservar-evidencias');
    note(t + 24 * MIN, id, 'Quatro falhas seguidas de sucesso a partir de dispositivo nunca visto para a conta. A titular confirmou por telefone que nao fez o acesso.');
    step(t + 26 * MIN, id, pb, 'revogar-sessoes');
    step(t + 27 * MIN, id, pb, 'bloquear-conta');
    incident(t + 29 * MIN, id, 'CONTAINED', { reason: 'Sessoes revogadas e conta bloqueada (simulado).' });
    step(t + 55 * MIN, id, pb, 'redefinir-credenciais');
    incident(t + 58 * MIN, id, 'ERADICATED');
    step(t + 3 * HOUR, id, pb, 'restabelecer-acesso');
    incident(t + 3 * HOUR + 4 * MIN, id, 'RECOVERED');
    step(t + 5 * HOUR, id, pb, 'registrar-licoes-aprendidas');
    incident(
      t + 5 * HOUR + 10 * MIN,
      id,
      'CLOSED',
      {
        classification: 'TRUE_POSITIVE',
        resolutionSummary: 'Credencial reutilizada de servico externo. Conta contida, credenciais redefinidas e acesso restabelecido apos validacao da titular.',
      },
      ANALYST,
    );
  }

  // 2) Dispositivo desconhecido da propria analista: falso positivo (notebook novo).
  {
    const t = -34 * HOUR;
    const [device] = run(t, 'unknown-device', 'ana-beatriz', 2);
    move(t + 6 * MIN, device, 'ACKNOWLEDGED');
    const id = promote(t + 11 * MIN, [device], ANALYST);
    incident(t + 12 * MIN, id, 'INVESTIGATING');
    note(t + 20 * MIN, id, 'Notebook novo entregue pela TI nesta manha (chamado sintetico SYN-4821).');
    incident(t + 26 * MIN, id, 'CLOSED', { classification: 'FALSE_POSITIVE', resolutionSummary: 'Dispositivo corporativo novo, ainda fora da linha de base. Inventario atualizado.' });
  }

  // 3) Dado sensivel exposto pelo gerente de unidade: incidente CRITICAL ainda em contencao.
  {
    const t = -27 * HOUR;
    const alerts = run(t, 'pii-exposed', 'roberto-nogueira', 2);
    alerts.forEach((a, i) => move(t + (3 + i) * MIN, a, 'ACKNOWLEDGED'));
    const id = promote(t + 9 * MIN, alerts, MANAGER, 'Exposicao de dado de cliente em texto puro - unidade 002');
    const pb = 'playbook-vazamento-de-dado';
    incident(t + 10 * MIN, id, 'INVESTIGATING');
    note(t + 15 * MIN, id, 'Os campos sensiveis chegaram ao SOC ja tokenizados; o texto puro estava apenas no sistema de origem.');
    step(t + 18 * MIN, id, pb, 'identificar-dado-exposto');
    step(t + 25 * MIN, id, pb, 'preservar-registro');
    incident(t + 40 * MIN, id, 'CONTAINED', { reason: 'Credencial exposta revogada (simulado).' }, MANAGER, 'SOC_MANAGER');
    note(t + 2 * HOUR, id, 'Aguardando parecer do DPO sintetico antes da erradicacao.', MANAGER);
  }

  // 4) Consulta massiva: um falso positivo (rotina de conciliacao) e um resolvido.
  {
    const t = -20 * HOUR;
    const [first, second] = run(t, 'mass-query', 'fernanda-lima', 16);
    move(t + 7 * MIN, first, 'ACKNOWLEDGED');
    move(t + 8 * MIN, second, 'ACKNOWLEDGED');
    move(t + 12 * MIN, first, 'IN_TRIAGE');
    move(t + 19 * MIN, first, 'FALSE_POSITIVE', 'Rotina mensal de conciliacao de carteira, previamente comunicada a gestao.');
    move(t + 20 * MIN, second, 'IN_TRIAGE');
    move(t + 22 * MIN, second, 'RESOLVED', 'Mesmo lote da conciliacao; volume dentro do esperado para o fechamento.');
  }

  // 5) Alteracoes administrativas da TI: em triagem.
  {
    const t = -6 * HOUR;
    const [admin] = run(t, 'admin-change', 'marina-souza', 2);
    move(t + 9 * MIN, admin, 'ACKNOWLEDGED');
    move(t + 15 * MIN, admin, 'IN_TRIAGE');
  }

  // 6) Login de madrugada da auditora: um reconhecido, outro novo.
  {
    const t = -3 * HOUR;
    const [first] = run(t, 'atypical-auth', 'patricia-gomes', 2);
    move(t + 5 * MIN, first, 'ACKNOWLEDGED');
  }

  // 7) Anomalia de API e 8) exportacao fora do padrao: chegaram ha pouco, ainda novos.
  run(-50 * MIN, 'api-anomaly', 'carlos-eduardo', 8);
  run(-12 * MIN, 'privilege-abuse', 'roberto-nogueira', 2);

  return state;
}
