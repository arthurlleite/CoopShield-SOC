package com.coopshield.soc.risk.infrastructure.kafka;

import com.coopshield.soc.risk.application.RiskAssessmentPublisher;
import com.coopshield.soc.risk.domain.RiskAssessment;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class KafkaRiskAssessmentPublisher implements RiskAssessmentPublisher {

    private final KafkaTemplate<Object, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public KafkaRiskAssessmentPublisher(KafkaTemplate<Object, Object> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publish(RiskAssessment assessment) {
        try {
            String payload = objectMapper.writeValueAsString(RiskAssessmentMessage.from(assessment));
            kafkaTemplate.send(RiskTopics.RISK_SCORES, assessment.correlationId(), payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize risk assessment " + assessment.assessmentId(), e);
        }
    }
}
