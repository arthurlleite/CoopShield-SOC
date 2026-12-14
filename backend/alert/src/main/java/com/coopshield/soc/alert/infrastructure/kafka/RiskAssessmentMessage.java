package com.coopshield.soc.alert.infrastructure.kafka;

import java.time.Instant;
import java.util.List;

/**
 * Espelho (JSON) de {@code RiskAssessmentMessage} do modulo {@code risk},
 * consumido de {@code security.risk-scores}. Deliberadamente duplicado, nao
 * compartilhado via dependencia de modulo - ver
 * docs/adr/ADR-013-pipeline-ingestao-normalizacao.md. {@code mitreTechnique},
 * {@code recommendedPlaybook}, {@code evidenceEventIds} e {@code detectedAt}
 * podem estar ausentes em mensagens anteriores a Fase 8.
 */
public record RiskAssessmentMessage(
        String assessmentId,
        String matchId,
        String ruleId,
        String ruleName,
        String actorUserId,
        String correlationId,
        String severity,
        String mitreTactic,
        String mitreTechnique,
        String recommendedPlaybook,
        int score,
        List<RiskFactorMessage> factors,
        List<String> evidenceEventIds,
        Instant detectedAt,
        Instant computedAt
) {
}
