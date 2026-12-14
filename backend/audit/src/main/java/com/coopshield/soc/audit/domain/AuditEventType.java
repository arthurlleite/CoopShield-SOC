package com.coopshield.soc.audit.domain;

/**
 * Tipos de evento de auditoria registrados pelo CoopShield SOC. A lista
 * cresce conforme novas fases adicionam acoes sensiveis a auditar (ex.:
 * destokenizacao, na Fase 9).
 *
 * <p>Os tipos de alerta, incidente e playbook (Fase 8) registram apenas
 * identificadores e estados - nunca o texto livre de notas, justificativas
 * ou resumos de encerramento, que pode conter dado sensivel digitado pelo
 * analista (ver docs/adr/ADR-017-alertas-incidentes-playbooks.md).
 */
public enum AuditEventType {
    AUTHENTICATION_SUCCESS,
    AUTHENTICATION_FAILURE,
    ACCOUNT_LOCKED,
    TOKEN_REFRESHED,
    TOKEN_REFRESH_DENIED,
    LOGOUT,
    AUTHORIZATION_DENIED,
    LOG_AUDIT_REPORT_GENERATED,
    DETOKENIZATION_GRANTED,
    DETOKENIZATION_DENIED,
    ALERT_STATUS_CHANGED,
    ALERT_ASSIGNED,
    INCIDENT_CREATED,
    INCIDENT_STATUS_CHANGED,
    INCIDENT_CLOSED,
    INCIDENT_ASSIGNED,
    INCIDENT_NOTE_ADDED,
    INCIDENT_EVIDENCE_ADDED,
    PLAYBOOK_STEP_EXECUTED
}
