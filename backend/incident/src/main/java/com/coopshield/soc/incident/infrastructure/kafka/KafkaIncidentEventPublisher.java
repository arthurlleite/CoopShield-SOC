package com.coopshield.soc.incident.infrastructure.kafka;

import com.coopshield.soc.incident.application.IncidentEvent;
import com.coopshield.soc.incident.application.IncidentEventPublisher;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class KafkaIncidentEventPublisher implements IncidentEventPublisher {

    private final KafkaTemplate<Object, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public KafkaIncidentEventPublisher(KafkaTemplate<Object, Object> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publish(IncidentEvent event) {
        try {
            String payload = objectMapper.writeValueAsString(IncidentLifecycleMessage.from(event));
            kafkaTemplate.send(IncidentTopics.INCIDENTS, event.incident().incidentId().toString(), payload);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize incident event " + event.eventId(), e);
        }
    }
}
