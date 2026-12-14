package com.coopshield.soc.risk.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Pontuacao de risco final (0-100), deterministica e explicavel, para uma
 * correspondencia de regra ({@code matchId}) do modulo {@code detection}.
 * {@code factors} carrega a decomposicao completa exigida por RF-09/RF-11 e
 * RNF-03 — nunca apenas o numero final. Ver
 * docs/adr/ADR-015-motor-de-risco.md.
 */
public record RiskAssessment(
        UUID assessmentId,
        UUID matchId,
        String ruleId,
        String ruleName,
        String actorUserId,
        String correlationId,
        String severity,
        String mitreTactic,
        int score,
        List<RiskFactor> factors,
        Instant computedAt
) {

    public RiskAssessment {
        Objects.requireNonNull(assessmentId, "assessmentId must not be null");
        Objects.requireNonNull(matchId, "matchId must not be null");
        Objects.requireNonNull(ruleId, "ruleId must not be null");
        Objects.requireNonNull(ruleName, "ruleName must not be null");
        Objects.requireNonNull(actorUserId, "actorUserId must not be null");
        Objects.requireNonNull(correlationId, "correlationId must not be null");
        Objects.requireNonNull(severity, "severity must not be null");
        Objects.requireNonNull(mitreTactic, "mitreTactic must not be null");
        Objects.requireNonNull(factors, "factors must not be null");
        Objects.requireNonNull(computedAt, "computedAt must not be null");
        if (factors.isEmpty()) {
            throw new IllegalArgumentException("factors must not be empty");
        }
        if (score < 0 || score > 100) {
            throw new IllegalArgumentException("score must be between 0 and 100");
        }
        factors = List.copyOf(factors);
    }
}
