package com.coopshield.soc.risk.infrastructure.kafka;

import com.coopshield.soc.risk.application.RiskEngine;
import com.coopshield.soc.risk.domain.RiskInput;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Consome {@code security.detection-alerts} e delega a {@link RiskEngine}.
 * Mensagens malformadas propagam a excecao de parsing para o error handler
 * padrao do container (mesma decisao de {@code NormalizedEventListener} em
 * {@code detection} - uma mensagem que ja passou pela deteccao da Fase 6 e,
 * por construcao, sempre valida).
 */
@Component
public class DetectionAlertListener {

    private final RiskEngine riskEngine;
    private final ObjectMapper objectMapper;

    public DetectionAlertListener(RiskEngine riskEngine, ObjectMapper objectMapper) {
        this.riskEngine = riskEngine;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
            topics = RiskTopics.DETECTION_ALERTS,
            groupId = "risk",
            properties = "auto.offset.reset=earliest")
    public void onDetectionAlert(String payload) throws Exception {
        DetectionMatchMessage message = objectMapper.readValue(payload, DetectionMatchMessage.class);
        riskEngine.assess(toRiskInput(message));
    }

    private RiskInput toRiskInput(DetectionMatchMessage message) {
        return new RiskInput(
                UUID.fromString(message.matchId()), message.ruleId(), message.ruleName(), message.actorUserId(),
                message.observedValue(), message.threshold(), message.evidenceEventIds(), message.severity(),
                message.mitreTactic(), message.mitreTechnique(), message.recommendedPlaybook(),
                message.correlationId(), message.detectedAt());
    }
}
