package com.coopshield.soc.incident.application;

/** Tipos de evento de ciclo de vida publicados em {@code security.incidents}. */
public enum IncidentEventType {
    INCIDENT_CREATED,
    INCIDENT_STATUS_CHANGED,
    INCIDENT_CLOSED,
    INCIDENT_ASSIGNED,
    INCIDENT_NOTE_ADDED,
    INCIDENT_EVIDENCE_ADDED,
    PLAYBOOK_STEP_EXECUTED
}
