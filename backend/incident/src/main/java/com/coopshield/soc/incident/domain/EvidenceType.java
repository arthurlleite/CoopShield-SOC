package com.coopshield.soc.incident.domain;

/**
 * Origem de uma evidencia: alerta promovido, evento de seguranca
 * normalizado (por {@code eventId}) ou artefato registrado pelo analista
 * (ex.: referencia a um relatorio de auditoria de logs).
 */
public enum EvidenceType {
    ALERT,
    SECURITY_EVENT,
    ANALYST_ARTIFACT
}
