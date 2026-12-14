package com.coopshield.soc.incident.domain;

/** Tipos de entrada da linha do tempo do incidente (RF-13). */
public enum TimelineEntryType {
    CREATED,
    STATUS_CHANGED,
    ASSIGNED,
    NOTE,
    EVIDENCE_ADDED,
    PLAYBOOK_STEP_EXECUTED
}
