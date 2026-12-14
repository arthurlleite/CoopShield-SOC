package com.coopshield.soc.incident.infrastructure;

import com.coopshield.soc.alert.application.AlertService;
import com.coopshield.soc.alert.domain.Alert;
import com.coopshield.soc.alert.domain.AlertStatus;
import com.coopshield.soc.alert.infrastructure.kafka.AlertTopics;
import com.coopshield.soc.alert.infrastructure.kafka.RiskAssessmentMessage;
import com.coopshield.soc.alert.infrastructure.kafka.RiskFactorMessage;
import com.coopshield.soc.incident.application.IncidentService;
import com.coopshield.soc.incident.domain.Incident;
import com.coopshield.soc.incident.domain.IncidentClassification;
import com.coopshield.soc.incident.domain.IncidentStatus;
import com.coopshield.soc.incident.infrastructure.kafka.IncidentTopics;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.bson.Document;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Prova a cadeia da Fase 8 contra Kafka e MongoDB reais: pontuacao em
 * {@code security.risk-scores} -&gt; alerta -&gt; reconhecimento -&gt; promocao a
 * incidente -&gt; passo de playbook simulado -&gt; encerramento, com cada evento
 * de ciclo de vida observado em {@code security.incidents} - ver
 * docs/adr/ADR-017-alertas-incidentes-playbooks.md.
 */
@SpringBootTest
@Testcontainers
class IncidentPipelineIntegrationTest {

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

    @Autowired
    private AlertService alertService;

    @Autowired
    private IncidentService incidentService;

    private KafkaConsumer<String, String> testConsumer;

    @BeforeEach
    void setUpConsumer() {
        Map<String, Object> props = KafkaTestUtils.consumerProps(
                KAFKA_CONTAINER.getBootstrapServers(), "test-observer-" + UUID.randomUUID(), "true");
        testConsumer = new KafkaConsumer<>(props, new StringDeserializer(), new StringDeserializer());
        testConsumer.subscribe(List.of(IncidentTopics.INCIDENTS));
        testConsumer.poll(Duration.ofMillis(500));
    }

    @AfterEach
    void tearDownConsumer() {
        testConsumer.close();
    }

    @Test
    void riskScoreBecomesAnAlertThatIsPromotedHandledAndClosedAsAnIncident() throws Exception {
        String matchId = UUID.randomUUID().toString();
        String correlationId = UUID.randomUUID().toString();
        RiskAssessmentMessage riskScore = new RiskAssessmentMessage(UUID.randomUUID().toString(), matchId,
                "RULE-001", "Multiplas falhas de login seguidas de sucesso", "synthetic-user-01", correlationId,
                "HIGH", "Credential Access", "T1110 - Brute Force", "playbook-conta-possivelmente-comprometida", 57,
                List.of(new RiskFactorMessage("SEVERITY", 45, "Severidade HIGH (+45)")),
                List.of(UUID.randomUUID().toString()), Instant.now().minusSeconds(1), Instant.now());
        kafkaTemplate.send(AlertTopics.RISK_SCORES, correlationId, objectMapper.writeValueAsString(riskScore));

        Query byMatch = Query.query(Criteria.where("matchId").is(matchId));
        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(mongoTemplate.exists(byMatch, "alerts")).isTrue());
        UUID alertId = UUID.fromString(mongoTemplate.findOne(byMatch, Document.class, "alerts").getString("_id"));

        alertService.transition(alertId, AlertStatus.ACKNOWLEDGED, null, "synthetic-soc-analyst-01");
        Incident incident = incidentService.create(List.of(alertId), null, null, "synthetic-soc-analyst-01");
        UUID incidentId = incident.incidentId();

        assertThat(incident.recommendedPlaybookId()).isEqualTo("playbook-conta-possivelmente-comprometida");
        Alert escalated = alertService.find(alertId).orElseThrow();
        assertThat(escalated.status()).isEqualTo(AlertStatus.ESCALATED);
        assertThat(escalated.incidentId()).isEqualTo(incidentId);

        incidentService.transition(incidentId, IncidentStatus.INVESTIGATING, null, null, null, "synthetic-soc-analyst-01",
                false);
        incidentService.executePlaybookStep(incidentId, "playbook-conta-possivelmente-comprometida",
                "revogar-sessoes", "synthetic-soc-analyst-01");
        incidentService.transition(incidentId, IncidentStatus.CLOSED, null, IncidentClassification.FALSE_POSITIVE,
                "Titular confirmou o acesso a partir de um novo aparelho", "synthetic-soc-manager-01", true);

        Document stored = mongoTemplate.findById(incidentId.toString(), Document.class, "incidents");
        assertThat(stored).isNotNull();
        assertThat(stored.getString("status")).isEqualTo("CLOSED");
        assertThat(stored.getList("playbookExecutions", Document.class)).singleElement()
                .satisfies(execution -> assertThat(execution.getBoolean("simulated")).isTrue());
        assertThat(alertService.find(alertId).orElseThrow().status()).isEqualTo(AlertStatus.RESOLVED);

        List<ConsumerRecord<String, String>> events = recordsFor(incidentId.toString(), 4);
        assertThat(events).allSatisfy(event -> assertThat(event.key()).isEqualTo(incidentId.toString()));
        assertThat(events).extracting(ConsumerRecord::value).anySatisfy(v -> assertThat(v).contains("INCIDENT_CREATED"))
                .anySatisfy(v -> assertThat(v).contains("PLAYBOOK_STEP_EXECUTED"))
                .anySatisfy(v -> assertThat(v).contains("INCIDENT_CLOSED"));
        assertThat(events).extracting(ConsumerRecord::value)
                .noneSatisfy(v -> assertThat(v).contains("novo aparelho"));
    }

    private List<ConsumerRecord<String, String>> recordsFor(String incidentId, int expected) {
        List<ConsumerRecord<String, String>> found = new ArrayList<>();
        long deadline = System.currentTimeMillis() + 30_000;
        while (System.currentTimeMillis() < deadline && found.size() < expected) {
            for (ConsumerRecord<String, String> record : testConsumer.poll(Duration.ofMillis(500))) {
                if (record.value().contains(incidentId)) {
                    found.add(record);
                }
            }
        }
        return found;
    }
}
