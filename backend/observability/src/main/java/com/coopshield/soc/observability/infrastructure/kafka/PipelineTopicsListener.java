package com.coopshield.soc.observability.infrastructure.kafka;

import com.coopshield.soc.observability.application.PipelineObserver;
import com.coopshield.soc.observability.domain.PipelineStage;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;

import java.util.HashMap;
import java.util.Map;
import java.util.OptionalInt;

/**
 * Observa todos os topicos de seguranca com um consumer group proprio
 * ({@code observability}), sem interferir nos consumidores de negocio: cada
 * mensagem e lida, os campos permitidos sao extraidos e a contagem vai para
 * {@link PipelineObserver}. Conteudo invalido (ex.: um registro que caiu na
 * dead-letter justamente por nao ser JSON) ainda e contado, so que sem
 * rotulos — e nunca e escrito em log, pois pode conter dado sensivel.
 */
public class PipelineTopicsListener {

    private static final Logger log = LoggerFactory.getLogger(PipelineTopicsListener.class);

    private final PipelineObserver observer;
    private final ObjectMapper objectMapper;

    public PipelineTopicsListener(PipelineObserver observer, ObjectMapper objectMapper) {
        this.observer = observer;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(
            id = "observability-pipeline",
            groupId = "observability",
            topics = {
                    "security.raw-events", "security.normalized-events", "security.dead-letter",
                    "security.detection-alerts", "security.risk-scores", "security.incidents"
            },
            properties = "auto.offset.reset=latest")
    public void onMessage(ConsumerRecord<String, String> record) {
        PipelineStage.fromTopic(record.topic()).ifPresent(stage -> observe(stage, record.value()));
    }

    void observe(PipelineStage stage, String payload) {
        Map<String, String> fields = new HashMap<>();
        OptionalInt score = OptionalInt.empty();
        JsonNode root = parse(payload);
        if (root != null && root.isObject()) {
            for (String field : stage.labelFields()) {
                JsonNode value = root.get(field);
                if (value != null && value.isValueNode() && !value.isNull()) {
                    fields.put(field, value.asText());
                }
            }
            JsonNode scoreNode = root.get("score");
            if (scoreNode != null && scoreNode.isNumber()) {
                score = OptionalInt.of(scoreNode.asInt());
            }
        }
        observer.observe(stage, fields, score);
    }

    private JsonNode parse(String payload) {
        if (payload == null || payload.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(payload);
        } catch (Exception malformed) {
            // Sem o payload na mensagem: ele pode carregar dado sensivel (RNF-02).
            log.debug("Mensagem nao-JSON contada sem rotulos ({})", malformed.getClass().getSimpleName());
            return null;
        }
    }
}
