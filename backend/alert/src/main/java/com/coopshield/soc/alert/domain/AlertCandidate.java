package com.coopshield.soc.alert.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Dados de uma pontuacao de risco (topico {@code security.risk-scores}) a
 * partir dos quais um alerta e criado. {@code mitreTechnique} e
 * {@code recommendedPlaybookId} podem ser nulos.
 */
public record AlertCandidate(
        UUID assessmentId,
        UUID matchId,
        String ruleId,
        String ruleName,
        String actorUserId,
        String correlationId,
        AlertSeverity severity,
        String mitreTactic,
        String mitreTechnique,
        String recommendedPlaybookId,
        int riskScore,
        List<AlertRiskFactor> riskFactors,
        List<String> evidenceEventIds,
        Instant detectedAt
) {

    public AlertCandidate {
        Objects.requireNonNull(assessmentId, "assessmentId must not be null");
        Objects.requireNonNull(matchId, "matchId must not be null");
        Objects.requireNonNull(ruleId, "ruleId must not be null");
        Objects.requireNonNull(ruleName, "ruleName must not be null");
        Objects.requireNonNull(actorUserId, "actorUserId must not be null");
        Objects.requireNonNull(correlationId, "correlationId must not be null");
        Objects.requireNonNull(severity, "severity must not be null");
        Objects.requireNonNull(mitreTactic, "mitreTactic must not be null");
        Objects.requireNonNull(riskFactors, "riskFactors must not be null");
        Objects.requireNonNull(evidenceEventIds, "evidenceEventIds must not be null");
        Objects.requireNonNull(detectedAt, "detectedAt must not be null");
        riskFactors = List.copyOf(riskFactors);
        evidenceEventIds = List.copyOf(evidenceEventIds);
    }
}
