package com.coopshield.soc.alert.infrastructure.web;

import com.coopshield.soc.alert.domain.Alert;
import com.coopshield.soc.alert.domain.AlertRiskFactor;
import com.coopshield.soc.alert.domain.AlertStatus;
import com.coopshield.soc.alert.domain.AlertTransition;

import java.time.Instant;
import java.util.List;

/**
 * Representacao de um alerta na API, incluindo explicabilidade (fatores de
 * risco, evidencias, MITRE) e as transicoes manuais permitidas a partir do
 * estado atual ({@code allowedTransitions}), para o frontend habilitar acoes.
 */
public record AlertResponse(
        String alertId, String assessmentId, String matchId, String ruleId, String ruleName, String actorUserId,
        String correlationId, String severity, String priority, String status, String mitreTactic,
        String mitreTechnique, int riskScore, List<RiskFactorResponse> riskFactors, List<String> evidenceEventIds,
        String recommendedPlaybookId, String assignee, String incidentId, Instant detectedAt, Instant createdAt,
        Instant acknowledgedAt, Instant resolvedAt, Instant updatedAt, List<TransitionResponse> history,
        List<String> allowedTransitions
) {

    public static AlertResponse from(Alert alert) {
        return new AlertResponse(
                alert.alertId().toString(), alert.assessmentId().toString(), alert.matchId().toString(),
                alert.ruleId(), alert.ruleName(), alert.actorUserId(), alert.correlationId(), alert.severity().name(),
                alert.priority().name(), alert.status().name(), alert.mitreTactic(), alert.mitreTechnique(),
                alert.riskScore(), alert.riskFactors().stream().map(RiskFactorResponse::from).toList(),
                alert.evidenceEventIds(), alert.recommendedPlaybookId(), alert.assignee(),
                alert.incidentId() == null ? null : alert.incidentId().toString(), alert.detectedAt(),
                alert.createdAt(), alert.acknowledgedAt(), alert.resolvedAt(), alert.updatedAt(),
                alert.history().stream().map(TransitionResponse::from).toList(),
                alert.status().manualTargets().stream().map(AlertStatus::name).toList());
    }

    public record RiskFactorResponse(String name, int points, String detail) {

        static RiskFactorResponse from(AlertRiskFactor factor) {
            return new RiskFactorResponse(factor.name(), factor.points(), factor.detail());
        }
    }

    public record TransitionResponse(String fromStatus, String toStatus, String actor, Instant at, String reason) {

        static TransitionResponse from(AlertTransition transition) {
            return new TransitionResponse(transition.fromStatus().name(), transition.toStatus().name(),
                    transition.actor(), transition.at(), transition.reason());
        }
    }
}
