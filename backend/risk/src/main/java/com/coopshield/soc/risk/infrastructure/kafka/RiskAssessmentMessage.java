package com.coopshield.soc.risk.infrastructure.kafka;

import com.coopshield.soc.risk.domain.RiskAssessment;

import java.time.Instant;
import java.util.List;

/**
 * Forma de serializacao (JSON) de {@link RiskAssessment}, publicada em
 * {@code security.risk-scores} e consumida pelo modulo {@code alert} (Fase 8).
 * {@code mitreTechnique}, {@code recommendedPlaybook}, {@code evidenceEventIds}
 * e {@code detectedAt} foram acrescentados na Fase 8 de forma compativel
 * (campos novos, nenhum removido) - ver
 * docs/adr/ADR-017-alertas-incidentes-playbooks.md.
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

    public static RiskAssessmentMessage from(RiskAssessment assessment) {
        return new RiskAssessmentMessage(
                assessment.assessmentId().toString(), assessment.matchId().toString(), assessment.ruleId(),
                assessment.ruleName(), assessment.actorUserId(), assessment.correlationId(), assessment.severity(),
                assessment.mitreTactic(), assessment.mitreTechnique(), assessment.recommendedPlaybook(),
                assessment.score(), assessment.factors().stream().map(RiskFactorMessage::from).toList(),
                assessment.evidenceEventIds(), assessment.detectedAt(), assessment.computedAt());
    }
}
