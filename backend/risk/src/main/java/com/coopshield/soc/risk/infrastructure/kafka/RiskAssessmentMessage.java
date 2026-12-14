package com.coopshield.soc.risk.infrastructure.kafka;

import com.coopshield.soc.risk.domain.RiskAssessment;

import java.time.Instant;
import java.util.List;

/**
 * Forma de serializacao (JSON) de {@link RiskAssessment}, publicada em
 * {@code security.risk-scores}.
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
        int score,
        List<RiskFactorMessage> factors,
        Instant computedAt
) {

    public static RiskAssessmentMessage from(RiskAssessment assessment) {
        return new RiskAssessmentMessage(
                assessment.assessmentId().toString(), assessment.matchId().toString(), assessment.ruleId(),
                assessment.ruleName(), assessment.actorUserId(), assessment.correlationId(), assessment.severity(),
                assessment.mitreTactic(), assessment.score(),
                assessment.factors().stream().map(RiskFactorMessage::from).toList(), assessment.computedAt());
    }
}
