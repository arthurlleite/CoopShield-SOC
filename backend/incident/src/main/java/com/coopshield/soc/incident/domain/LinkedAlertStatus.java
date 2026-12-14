package com.coopshield.soc.incident.domain;

/**
 * Espelho dos estados de alerta do modulo {@code alert}, para que o dominio
 * de incidentes (metricas) nao dependa do dominio de alertas. O adaptador
 * converte por nome: um estado novo em {@code alert} sem correspondente aqui
 * falha explicitamente (ver teste do adaptador).
 */
public enum LinkedAlertStatus {
    NEW,
    ACKNOWLEDGED,
    IN_TRIAGE,
    ESCALATED,
    RESOLVED,
    FALSE_POSITIVE;

    public boolean active() {
        return this == NEW || this == ACKNOWLEDGED || this == IN_TRIAGE;
    }
}
