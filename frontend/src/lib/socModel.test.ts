import { describe, expect, it } from 'vitest';
import type { AlertStatus, IncidentStatus, Role } from './api/types';
import { ALERT_STATUSES, INCIDENT_STATUSES, ROLES } from './api/types';
import {
  acceptsResponseActions,
  alertManualTargets,
  alertRequiresReason,
  can,
  canAlertTransition,
  canAlertTransitionManually,
  canCloseIncident,
  canIncidentTransition,
  closingClassifications,
  compareSeverity,
  groupStepsByPhase,
  isAlertActive,
  isAlertClosed,
  isAlertPromotable,
  isIncidentOpen,
  maxSeverity,
  priorityFromScore,
  rolesFor,
} from './socModel';

describe('maquina de estados do alerta (ADR-017)', () => {
  it('permite exatamente as transicoes do diagrama', () => {
    const allowed = ALERT_STATUSES.flatMap((from) => ALERT_STATUSES.filter((to) => canAlertTransition(from, to)).map((to) => `${from}->${to}`));
    expect(allowed).toEqual([
      'NEW->ACKNOWLEDGED',
      'ACKNOWLEDGED->IN_TRIAGE',
      'ACKNOWLEDGED->ESCALATED',
      'ACKNOWLEDGED->FALSE_POSITIVE',
      'IN_TRIAGE->ESCALATED',
      'IN_TRIAGE->RESOLVED',
      'IN_TRIAGE->FALSE_POSITIVE',
      'ESCALATED->RESOLVED',
      'RESOLVED->IN_TRIAGE',
      'FALSE_POSITIVE->IN_TRIAGE',
    ]);
  });

  it('nunca entra nem sai de ESCALATED manualmente', () => {
    expect(canAlertTransitionManually('ACKNOWLEDGED', 'ESCALATED')).toBe(false);
    expect(canAlertTransitionManually('ESCALATED', 'RESOLVED')).toBe(false);
    expect(alertManualTargets('ESCALATED')).toEqual([]);
    expect(alertManualTargets('ACKNOWLEDGED')).toEqual(['IN_TRIAGE', 'FALSE_POSITIVE']);
    expect(alertManualTargets('NEW')).toEqual(['ACKNOWLEDGED']);
  });

  it('exige justificativa para encerrar ou reabrir', () => {
    const cases: [AlertStatus, AlertStatus, boolean][] = [
      ['IN_TRIAGE', 'RESOLVED', true],
      ['ACKNOWLEDGED', 'FALSE_POSITIVE', true],
      ['RESOLVED', 'IN_TRIAGE', true],
      ['FALSE_POSITIVE', 'IN_TRIAGE', true],
      ['NEW', 'ACKNOWLEDGED', false],
      ['ACKNOWLEDGED', 'IN_TRIAGE', false],
    ];
    for (const [from, to, expected] of cases) expect(alertRequiresReason(from, to)).toBe(expected);
  });

  it('classifica estados ativos, encerrados e promoviveis', () => {
    expect(ALERT_STATUSES.filter(isAlertActive)).toEqual(['NEW', 'ACKNOWLEDGED', 'IN_TRIAGE']);
    expect(ALERT_STATUSES.filter(isAlertClosed)).toEqual(['RESOLVED', 'FALSE_POSITIVE']);
    expect(ALERT_STATUSES.filter(isAlertPromotable)).toEqual(['ACKNOWLEDGED', 'IN_TRIAGE']);
  });

  it.each([
    [100, 'P1'],
    [80, 'P1'],
    [79, 'P2'],
    [60, 'P2'],
    [59, 'P3'],
    [40, 'P3'],
    [39, 'P4'],
    [0, 'P4'],
  ])('prioridade de %i = %s', (score, priority) => {
    expect(priorityFromScore(score)).toBe(priority);
  });
});

describe('ciclo de vida do incidente (NIST SP 800-61)', () => {
  it('segue a ordem e CLOSED e terminal', () => {
    const allowed = INCIDENT_STATUSES.flatMap((from) => INCIDENT_STATUSES.filter((to) => canIncidentTransition(from, to)).map((to) => `${from}->${to}`));
    expect(allowed).toEqual(['OPEN->INVESTIGATING', 'INVESTIGATING->CONTAINED', 'INVESTIGATING->CLOSED', 'CONTAINED->ERADICATED', 'ERADICATED->RECOVERED', 'RECOVERED->CLOSED']);
    expect(isIncidentOpen('CLOSED')).toBe(false);
    expect(isIncidentOpen('RECOVERED')).toBe(true);
  });

  it('aceita passos de playbook so em tratamento ativo', () => {
    const accepting: IncidentStatus[] = INCIDENT_STATUSES.filter(acceptsResponseActions);
    expect(accepting).toEqual(['INVESTIGATING', 'CONTAINED', 'ERADICATED', 'RECOVERED']);
  });

  it('restringe a classificacao de encerramento pelo estado', () => {
    expect(closingClassifications('INVESTIGATING')).toEqual(['FALSE_POSITIVE', 'BENIGN_POSITIVE']);
    expect(closingClassifications('RECOVERED')).toEqual(['TRUE_POSITIVE']);
    expect(closingClassifications('CONTAINED')).toEqual([]);
  });

  it('encerrar incidente critico exige gerente do SOC', () => {
    expect(canCloseIncident('SOC_ANALYST', 'CRITICAL')).toBe(false);
    expect(canCloseIncident('SOC_MANAGER', 'CRITICAL')).toBe(true);
    expect(canCloseIncident('SOC_ANALYST', 'HIGH')).toBe(true);
  });

  it('compara severidades pela ordem do enum', () => {
    expect(maxSeverity(['LOW', 'CRITICAL', 'MEDIUM'])).toBe('CRITICAL');
    expect(maxSeverity([])).toBe('LOW');
    expect(compareSeverity('HIGH', 'MEDIUM')).toBeGreaterThan(0);
  });

  it('agrupa passos por fase NIST na ordem do ciclo', () => {
    const groups = groupStepsByPhase([
      { phase: 'CONTAINMENT', order: 3 },
      { phase: 'DETECTION_AND_ANALYSIS', order: 2 },
      { phase: 'DETECTION_AND_ANALYSIS', order: 1 },
    ]);
    expect(groups.map((g) => g.phase)).toEqual(['DETECTION_AND_ANALYSIS', 'CONTAINMENT']);
    expect(groups[0].steps.map((s) => s.order)).toEqual([1, 2]);
  });
});

describe('permissoes por perfil (SecurityConfig)', () => {
  const matrix = (capability: Parameters<typeof can>[1]) => ROLES.filter((r: Role) => can(r, capability));
  it('espelha a matriz de perfis', () => {
    expect(matrix('soc.metrics')).toEqual(['SOC_ANALYST', 'SOC_MANAGER', 'AUDITOR']);
    expect(matrix('soc.alerts')).toEqual(['SOC_ANALYST', 'SOC_MANAGER']);
    expect(matrix('soc.incidents')).toEqual(['SOC_ANALYST', 'SOC_MANAGER']);
    expect(matrix('lab.run')).toHaveLength(6);
    expect(matrix('detection.read')).toHaveLength(6);
    expect(matrix('dataprotection.use')).toEqual(['SOC_ANALYST', 'SOC_MANAGER', 'AUDITOR']);
    expect(rolesFor('dataprotection.audit')).toEqual(['AUDITOR', 'SOC_MANAGER']);
  });
});
