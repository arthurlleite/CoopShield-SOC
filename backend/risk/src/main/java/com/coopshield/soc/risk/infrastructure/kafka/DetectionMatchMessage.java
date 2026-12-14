package com.coopshield.soc.risk.infrastructure.kafka;

import java.time.Instant;
import java.util.List;

/**
 * Espelho (JSON) de {@code DetectionMatchMessage} do modulo {@code detection},
 * consumido de {@code security.detection-alerts}. Deliberadamente duplicado,
 * nao compartilhado via dependencia de modulo - ver
 * docs/adr/ADR-013-pipeline-ingestao-normalizacao.md.
 */
public record DetectionMatchMessage(
        String matchId,
        String ruleId,
        String ruleName,
        String actorUserId,
        int observedValue,
        int threshold,
        List<String> evidenceEventIds,
        String severity,
        int riskScore,
        String mitreTactic,
        String mitreTechnique,
        String recommendedPlaybook,
        String correlationId,
        Instant detectedAt
) {
}
