package com.coopshield.soc.app;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Fase 11: probes de liveness/readiness (com MongoDB e Kafka no grupo
 * readiness), correlation ID em toda resposta, metricas Prometheus da API e
 * do pipeline de seguranca. O Prometheus e exposto aqui na porta principal
 * apenas para o teste; em execucao ele fica so na porta de gerenciamento
 * interna do perfil docker (ADR-019).
 */
@TestPropertySource(properties = "management.endpoints.web.exposure.include=health,info,prometheus")
class ObservabilityEndpointsIntegrationTest extends AbstractIntegrationTest {

    private static final String DETECTION_MESSAGE = """
            {"matchId":"7d0f1b7e-0f7c-4a52-9d1e-6a9f3f3f2a10","ruleId":"DR-OBS-TEST","ruleName":"Teste",
             "actorUserId":"u-obs","observedValue":5,"threshold":3,"evidenceEventIds":[],"severity":"HIGH",
             "riskScore":70,"mitreTactic":"Credential Access","mitreTechnique":"T1110","recommendedPlaybook":"PB-01",
             "correlationId":"5b3c1d2e-3f4a-4b5c-8d6e-7f8091a2b3c4","detectedAt":"2026-12-14T12:00:00Z"}""";

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private KafkaTemplate<Object, Object> kafkaTemplate;

    @Test
    void livenessAndReadinessProbesAreUp() {
        assertThat(get("/actuator/health/liveness").getBody()).contains("\"status\":\"UP\"");
        ResponseEntity<String> readiness = get("/actuator/health/readiness");
        assertThat(readiness.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(readiness.getBody()).contains("\"status\":\"UP\"");
    }

    @Test
    void everyResponseCarriesACorrelationIdAndAValidOneIsEchoed() {
        assertThat(get("/actuator/health").getHeaders().getFirst("X-Correlation-Id")).matches("[0-9a-f-]{36}");

        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Correlation-Id", "0f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a");
        ResponseEntity<String> unauthorized = restTemplate.exchange(
                "http://localhost:" + port + "/api/v1/risk/assessments", HttpMethod.GET, new HttpEntity<>(headers), String.class);

        assertThat(unauthorized.getStatusCode().value()).isEqualTo(401);
        assertThat(unauthorized.getHeaders().getFirst("X-Correlation-Id")).isEqualTo("0f8e7d6c-5b4a-4392-8170-6f5e4d3c2b1a");
    }

    @Test
    void prometheusExposesApiAndPipelineMetrics() {
        get("/actuator/health");

        String metrics = get("/actuator/prometheus").getBody();

        assertThat(metrics)
                .contains("http_server_requests_seconds")
                .contains("application=\"coopshield-soc\"")
                .contains("coopshield_pipeline_last_message_seconds{")
                .contains("stage=\"ingested\"");
    }

    @Test
    void pipelineListenerCountsDetectionsFromKafka() {
        // O listener le a partir do offset mais recente: reenvia ate a particao ser atribuida.
        await().atMost(Duration.ofSeconds(60)).pollInterval(Duration.ofSeconds(2)).untilAsserted(() -> {
            kafkaTemplate.send("security.detection-alerts", "5b3c1d2e-3f4a-4b5c-8d6e-7f8091a2b3c4", DETECTION_MESSAGE);
            assertThat(get("/actuator/prometheus").getBody())
                    .contains("coopshield_pipeline_detected_total{")
                    .contains("rule_id=\"dr-obs-test\"")
                    .doesNotContain("u-obs");
        });
    }

    private ResponseEntity<String> get(String path) {
        return restTemplate.getForEntity("http://localhost:" + port + path, String.class);
    }
}
