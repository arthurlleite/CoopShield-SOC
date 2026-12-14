package com.coopshield.soc.alert.infrastructure;

import com.coopshield.soc.alert.infrastructure.kafka.AlertTopics;
import com.coopshield.soc.alert.infrastructure.kafka.RiskAssessmentMessage;
import com.coopshield.soc.alert.infrastructure.kafka.RiskFactorMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.kafka.core.KafkaTemplate;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Prova o consumidor de {@code security.risk-scores} contra Kafka e MongoDB
 * reais: uma pontuacao vira um alerta NEW com fatores e evidencias, e a
 * entrega duplicada da mesma mensagem nao cria um segundo alerta (indice
 * unico em {@code matchId}) - ver docs/adr/ADR-017-alertas-incidentes-playbooks.md.
 */
@SpringBootTest
@Testcontainers
class AlertPipelineIntegrationTest {

    @Container
    @ServiceConnection
    static final MongoDBContainer MONGO_DB_CONTAINER = new MongoDBContainer("mongo:7");

    // Ver docs/adr/ADR-013-pipeline-ingestao-normalizacao.md sobre a imagem Confluent.
    @Container
    @ServiceConnection
    static final KafkaContainer KAFKA_CONTAINER = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.7.1"));

    @Autowired
    private KafkaTemplate<Object, Object> kafkaTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Test
    void riskScoreBecomesExactlyOneAlertEvenWhenDeliveredTwice() throws Exception {
        String matchId = UUID.randomUUID().toString();
        String correlationId = UUID.randomUUID().toString();
        RiskAssessmentMessage message = new RiskAssessmentMessage(UUID.randomUUID().toString(), matchId, "RULE-001",
                "Multiplas falhas de login seguidas de sucesso", "synthetic-user-01", correlationId, "HIGH",
                "Credential Access", "T1110 - Brute Force", "playbook-conta-possivelmente-comprometida", 57,
                List.of(new RiskFactorMessage("SEVERITY", 45, "Severidade HIGH (+45)"),
                        new RiskFactorMessage("MITRE_TACTIC", 12, "Credential Access (+12)")),
                List.of(UUID.randomUUID().toString()), Instant.now().minusSeconds(2), Instant.now());
        String payload = objectMapper.writeValueAsString(message);

        kafkaTemplate.send(AlertTopics.RISK_SCORES, correlationId, payload);
        kafkaTemplate.send(AlertTopics.RISK_SCORES, correlationId, payload);

        Query byMatch = Query.query(Criteria.where("matchId").is(matchId));
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(mongoTemplate.exists(byMatch, "alerts")).isTrue());
        // Da tempo para a segunda entrega (mesma particao, logo depois) ser processada antes de contar.
        await().pollDelay(Duration.ofSeconds(3)).atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                assertThat(mongoTemplate.count(byMatch, "alerts")).isEqualTo(1));

        Document alert = mongoTemplate.findOne(byMatch, Document.class, "alerts");
        assertThat(alert).isNotNull();
        assertThat(alert.getString("status")).isEqualTo("NEW");
        assertThat(alert.getString("priority")).isEqualTo("P3");
        assertThat(alert.getString("recommendedPlaybookId")).isEqualTo("playbook-conta-possivelmente-comprometida");
        assertThat(alert.getList("riskFactors", Document.class)).hasSize(2);
        assertThat(alert.getList("evidenceEventIds", String.class)).isEqualTo(message.evidenceEventIds());

        List<Document> indexes = mongoTemplate.getCollection("alerts").listIndexes().into(new ArrayList<>());
        assertThat(indexes).anySatisfy(index -> {
            assertThat(index.getString("name")).isEqualTo("alerts_matchId_unique");
            assertThat(index.getBoolean("unique")).isTrue();
        });
    }
}
