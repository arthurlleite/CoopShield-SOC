package com.coopshield.soc.risk.infrastructure;

import com.coopshield.soc.risk.infrastructure.kafka.DetectionMatchMessage;
import com.coopshield.soc.risk.infrastructure.kafka.RiskTopics;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Prova o motor de risco contra Kafka e MongoDB reais: publica uma
 * correspondencia de regra sintetica em {@code security.detection-alerts} e
 * observa {@code risk_assessments} (MongoDB) e {@code security.risk-scores}
 * (Kafka) - ver docs/adr/ADR-015-motor-de-risco.md.
 */
@SpringBootTest
@Testcontainers
class RiskPipelineIntegrationTest {

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO_DB_CONTAINER = new MongoDBContainer("mongo:7");

    // Ver docs/adr/ADR-013-pipeline-ingestao-normalizacao.md sobre por que se
    // usa a imagem Confluent aqui em vez de apache/kafka (usado no
    // docker-compose de execucao).
    @Container
    @ServiceConnection
    static final KafkaContainer KAFKA_CONTAINER = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.7.1"));

    @Autowired
    private KafkaTemplate<Object, Object> kafkaTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MongoTemplate mongoTemplate;

    private KafkaConsumer<String, String> testConsumer;

    @BeforeEach
    void setUpConsumer() {
        Map<String, Object> props = KafkaTestUtils.consumerProps(
                KAFKA_CONTAINER.getBootstrapServers(), "test-observer-" + UUID.randomUUID(), "true");
        testConsumer = new KafkaConsumer<>(props, new StringDeserializer(), new StringDeserializer());
        testConsumer.subscribe(List.of(RiskTopics.RISK_SCORES));
        testConsumer.poll(Duration.ofMillis(500));
    }

    @AfterEach
    void tearDownConsumer() {
        testConsumer.close();
    }

    @Test
    void detectionAlertProducesAPersistedAndPublishedRiskAssessment() throws Exception {
        String matchId = UUID.randomUUID().toString();
        String correlationId = UUID.randomUUID().toString();

        DetectionMatchMessage message = new DetectionMatchMessage(
                matchId, "RULE-010", "Exposicao de dado sensivel", "synthetic-user-01", 1, 1,
                List.of(UUID.randomUUID().toString()), "CRITICAL", 80, "Credential Access", null, "isolate-account",
                correlationId, Instant.now());

        kafkaTemplate.send(RiskTopics.DETECTION_ALERTS, correlationId, objectMapper.writeValueAsString(message));

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(mongoTemplate.exists(
                        Query.query(Criteria.where("correlationId").is(correlationId)), "risk_assessments"))
                        .isTrue());

        org.bson.Document persisted = mongoTemplate.findOne(
                Query.query(Criteria.where("correlationId").is(correlationId)), org.bson.Document.class, "risk_assessments");
        assertThat(persisted).isNotNull();
        assertThat(persisted.getString("matchId")).isEqualTo(matchId);
        assertThat(persisted.getString("ruleId")).isEqualTo("RULE-010");
        assertThat(persisted.getInteger("score")).isEqualTo(82); // CRITICAL(70) + CredentialAccess(12) + 0 + 0
        assertThat(persisted.getList("factors", org.bson.Document.class)).hasSize(4);
        assertThat(persisted.getList("evidenceEventIds", String.class)).isEqualTo(message.evidenceEventIds());
        assertThat(persisted.getString("recommendedPlaybook")).isEqualTo("isolate-account");

        ConsumerRecord<String, String> published = findRecord(correlationId);
        assertThat(published).isNotNull();
        assertThat(published.key()).isEqualTo(correlationId);
        assertThat(published.value()).contains("RULE-010").contains("\"score\":82");
    }

    private ConsumerRecord<String, String> findRecord(String correlationId) {
        long deadline = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < deadline) {
            var records = testConsumer.poll(Duration.ofMillis(500));
            for (ConsumerRecord<String, String> record : records) {
                if (record.value().contains(correlationId)) {
                    return record;
                }
            }
        }
        return null;
    }
}
