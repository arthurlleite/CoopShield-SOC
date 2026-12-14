package com.coopshield.soc.incident.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Visao somente leitura de um alerta, do ponto de vista do incidente:
 * o necessario para compor o incidente (regra, ator, evidencias, playbook
 * indicado) e para as metricas do SOC (instantes do ciclo de vida).
 * Opcionais: {@code recommendedPlaybookId}, {@code acknowledgedAt},
 * {@code resolvedAt}.
 */
public record AlertSnapshot(
        UUID alertId,
        String ruleId,
        String ruleName,
        String actorUserId,
        String correlationId,
        IncidentSeverity severity,
        LinkedAlertStatus status,
        int riskScore,
        List<String> evidenceEventIds,
        String recommendedPlaybookId,
        Instant detectedAt,
        Instant createdAt,
        Instant acknowledgedAt,
        Instant resolvedAt
) {

    public AlertSnapshot {
        Objects.requireNonNull(alertId, "alertId must not be null");
        Objects.requireNonNull(ruleId, "ruleId must not be null");
        Objects.requireNonNull(ruleName, "ruleName must not be null");
        Objects.requireNonNull(actorUserId, "actorUserId must not be null");
        Objects.requireNonNull(correlationId, "correlationId must not be null");
        Objects.requireNonNull(severity, "severity must not be null");
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(evidenceEventIds, "evidenceEventIds must not be null");
        Objects.requireNonNull(detectedAt, "detectedAt must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        evidenceEventIds = List.copyOf(evidenceEventIds);
    }
}
