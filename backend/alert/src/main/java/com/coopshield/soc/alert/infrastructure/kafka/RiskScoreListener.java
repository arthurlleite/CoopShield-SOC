package com.coopshield.soc.alert.infrastructure.kafka;

import com.coopshield.soc.alert.application.AlertService;
import com.coopshield.soc.alert.domain.AlertCandidate;
import com.coopshield.soc.alert.domain.AlertRiskFactor;
import com.coopshield.soc.alert.domain.AlertSeverity;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Consome {@code security.risk-scores} e cria um alerta por pontuacao,
 * delegando a {@link AlertService#ingest} (idempotente por {@code matchId}).
 * Mensagens malformadas propagam a excecao para o error handler padrao do
 * container - mesma decisao de {@code DetectionAlertListener} em {@code risk}.
 */
@Component
public class RiskScoreListener {

    private final AlertService alertService;
    private final ObjectMapper objectMapper;

    public RiskScoreListener(AlertService alertService, ObjectMapper objectMapper) {
        this.alertService = alertService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
            topics = AlertTopics.RISK_SCORES,
            groupId = "alert",
            properties = "auto.offset.reset=earliest")
    public void onRiskScore(String payload) throws Exception {
        RiskAssessmentMessage message = objectMapper.readValue(payload, RiskAssessmentMessage.class);
        alertService.ingest(toCandidate(message));
    }

    static AlertCandidate toCandidate(RiskAssessmentMessage message) {
        List<AlertRiskFactor> factors = message.factors() == null ? List.of()
                : message.factors().stream()
                .map(factor -> new AlertRiskFactor(factor.name(), factor.points(), factor.detail()))
                .toList();
        return new AlertCandidate(
                UUID.fromString(message.assessmentId()), UUID.fromString(message.matchId()), message.ruleId(),
                message.ruleName(), message.actorUserId(), message.correlationId(),
                AlertSeverity.valueOf(message.severity()), message.mitreTactic(), message.mitreTechnique(),
                message.recommendedPlaybook(), message.score(), factors,
                message.evidenceEventIds() == null ? List.of() : message.evidenceEventIds(),
                message.detectedAt() == null ? message.computedAt() : message.detectedAt());
    }
}
