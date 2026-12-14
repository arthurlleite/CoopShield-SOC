package com.coopshield.soc.alert.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Alerta de seguranca persistente (RF-11), criado a partir de uma pontuacao
 * de risco final. Imutavel: cada operacao retorna uma nova instancia com o
 * historico acrescido. {@code version} e o controle de concorrencia otimista
 * da persistencia (nulo antes do primeiro armazenamento).
 *
 * <p>Campos opcionais (podem ser nulos): {@code mitreTechnique},
 * {@code recommendedPlaybookId}, {@code assignee}, {@code incidentId},
 * {@code acknowledgedAt}, {@code resolvedAt}, {@code version}.
 */
public record Alert(
        UUID alertId,
        UUID assessmentId,
        UUID matchId,
        String ruleId,
        String ruleName,
        String actorUserId,
        String correlationId,
        AlertSeverity severity,
        AlertPriority priority,
        AlertStatus status,
        String mitreTactic,
        String mitreTechnique,
        int riskScore,
        List<AlertRiskFactor> riskFactors,
        List<String> evidenceEventIds,
        String recommendedPlaybookId,
        String assignee,
        UUID incidentId,
        Instant detectedAt,
        Instant createdAt,
        Instant acknowledgedAt,
        Instant resolvedAt,
        Instant updatedAt,
        List<AlertTransition> history,
        Long version
) {

    public Alert {
        Objects.requireNonNull(alertId, "alertId must not be null");
        Objects.requireNonNull(assessmentId, "assessmentId must not be null");
        Objects.requireNonNull(matchId, "matchId must not be null");
        Objects.requireNonNull(ruleId, "ruleId must not be null");
        Objects.requireNonNull(ruleName, "ruleName must not be null");
        Objects.requireNonNull(actorUserId, "actorUserId must not be null");
        Objects.requireNonNull(correlationId, "correlationId must not be null");
        Objects.requireNonNull(severity, "severity must not be null");
        Objects.requireNonNull(priority, "priority must not be null");
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(mitreTactic, "mitreTactic must not be null");
        Objects.requireNonNull(riskFactors, "riskFactors must not be null");
        Objects.requireNonNull(evidenceEventIds, "evidenceEventIds must not be null");
        Objects.requireNonNull(detectedAt, "detectedAt must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        Objects.requireNonNull(history, "history must not be null");
        if (riskScore < 0 || riskScore > 100) {
            throw new IllegalArgumentException("riskScore must be between 0 and 100");
        }
        riskFactors = List.copyOf(riskFactors);
        evidenceEventIds = List.copyOf(evidenceEventIds);
        history = List.copyOf(history);
    }

    /** Cria um alerta NEW, com prioridade derivada da pontuacao (ver {@link AlertPriority}). */
    public static Alert create(AlertCandidate candidate, UUID alertId, Instant now) {
        return new Alert(alertId, candidate.assessmentId(), candidate.matchId(), candidate.ruleId(),
                candidate.ruleName(), candidate.actorUserId(), candidate.correlationId(), candidate.severity(),
                AlertPriority.fromScore(candidate.riskScore()), AlertStatus.NEW, candidate.mitreTactic(),
                candidate.mitreTechnique(), candidate.riskScore(), candidate.riskFactors(),
                candidate.evidenceEventIds(), candidate.recommendedPlaybookId(), null, null,
                candidate.detectedAt(), now, null, null, now, List.of(), null);
    }

    /**
     * Aplica uma transicao da maquina de estados. Rejeita transicoes fora do
     * diagrama ({@link IllegalAlertTransitionException}) e encerramentos ou
     * reaberturas sem justificativa ({@link InvalidAlertCommandException}).
     */
    public Alert transitionTo(AlertStatus target, String actor, String reason, Instant at) {
        Objects.requireNonNull(target, "target must not be null");
        Objects.requireNonNull(actor, "actor must not be null");
        Objects.requireNonNull(at, "at must not be null");
        if (!status.canTransitionTo(target)) {
            throw IllegalAlertTransitionException.of(status, target);
        }
        String normalizedReason = reason == null || reason.isBlank() ? null : reason.strip();
        if (normalizedReason == null && status.requiresReasonToReach(target)) {
            throw new InvalidAlertCommandException("A reason is required for transition " + status + " -> " + target);
        }
        Instant newAcknowledgedAt = acknowledgedAt == null && target == AlertStatus.ACKNOWLEDGED ? at : acknowledgedAt;
        Instant newResolvedAt = target.closed() ? at : null;
        List<AlertTransition> newHistory = new ArrayList<>(history);
        newHistory.add(new AlertTransition(status, target, actor, at, normalizedReason));
        return new Alert(alertId, assessmentId, matchId, ruleId, ruleName, actorUserId, correlationId, severity,
                priority, target, mitreTactic, mitreTechnique, riskScore, riskFactors, evidenceEventIds,
                recommendedPlaybookId, assignee, incidentId, detectedAt, createdAt, newAcknowledgedAt, newResolvedAt,
                at, newHistory, version);
    }

    /** Promocao a incidente (RF-12): ESCALATED e vinculo com o incidente. */
    public Alert escalate(UUID targetIncidentId, String actor, Instant at) {
        Objects.requireNonNull(targetIncidentId, "targetIncidentId must not be null");
        Alert escalated = transitionTo(AlertStatus.ESCALATED, actor, "Promovido ao incidente " + targetIncidentId, at);
        return escalated.withIncident(targetIncidentId);
    }

    /** Encerramento do incidente ao qual o alerta foi promovido: ESCALATED -> RESOLVED. */
    public Alert resolveByIncident(UUID closedIncidentId, String actor, Instant at) {
        if (status != AlertStatus.ESCALATED || !closedIncidentId.equals(incidentId)) {
            throw new IllegalAlertTransitionException(
                    "Alert " + alertId + " is not escalated to incident " + closedIncidentId);
        }
        return transitionTo(AlertStatus.RESOLVED, actor, "Incidente " + closedIncidentId + " encerrado", at);
    }

    /** Atribuicao a um analista; so faz sentido enquanto o alerta aguarda decisao. */
    public Alert assignTo(String newAssignee, Instant at) {
        Objects.requireNonNull(newAssignee, "newAssignee must not be null");
        Objects.requireNonNull(at, "at must not be null");
        if (!status.active()) {
            throw new IllegalAlertTransitionException("Alert in status " + status + " cannot be reassigned");
        }
        return new Alert(alertId, assessmentId, matchId, ruleId, ruleName, actorUserId, correlationId, severity,
                priority, status, mitreTactic, mitreTechnique, riskScore, riskFactors, evidenceEventIds,
                recommendedPlaybookId, newAssignee, incidentId, detectedAt, createdAt, acknowledgedAt, resolvedAt, at,
                history, version);
    }

    private Alert withIncident(UUID newIncidentId) {
        return new Alert(alertId, assessmentId, matchId, ruleId, ruleName, actorUserId, correlationId, severity,
                priority, status, mitreTactic, mitreTechnique, riskScore, riskFactors, evidenceEventIds,
                recommendedPlaybookId, assignee, newIncidentId, detectedAt, createdAt, acknowledgedAt, resolvedAt,
                updatedAt, history, version);
    }
}
