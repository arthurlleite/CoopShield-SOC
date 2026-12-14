package com.coopshield.soc.risk.infrastructure.web;

import com.coopshield.soc.risk.domain.RiskAssessment;

import java.time.Instant;
import java.util.List;

public record RiskAssessmentResponse(
        String assessmentId, String matchId, String ruleId, String ruleName, String actorUserId,
        String correlationId, String severity, String mitreTactic, String mitreTechnique, String recommendedPlaybook,
        int score, List<RiskFactorResponse> factors, List<String> evidenceEventIds, Instant detectedAt,
        Instant computedAt
) {

    public static RiskAssessmentResponse from(RiskAssessment assessment) {
        return new RiskAssessmentResponse(
                assessment.assessmentId().toString(), assessment.matchId().toString(), assessment.ruleId(),
                assessment.ruleName(), assessment.actorUserId(), assessment.correlationId(), assessment.severity(),
                assessment.mitreTactic(), assessment.mitreTechnique(), assessment.recommendedPlaybook(),
                assessment.score(), assessment.factors().stream().map(RiskFactorResponse::from).toList(),
                assessment.evidenceEventIds(), assessment.detectedAt(), assessment.computedAt());
    }
}
