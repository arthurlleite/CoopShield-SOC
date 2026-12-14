package com.coopshield.soc.app;

import com.coopshield.soc.identity.infrastructure.web.TokenResponse;
import com.coopshield.soc.risk.infrastructure.web.RiskAssessmentResponse;
import com.coopshield.soc.simulation.domain.Characters;
import com.coopshield.soc.simulation.domain.Scenario;
import com.coopshield.soc.simulation.infrastructure.web.RunResponse;
import com.coopshield.soc.simulation.infrastructure.web.StartRunRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Prova a cadeia completa ponta a ponta ate o motor de risco: simulacao ->
 * ingestao -> normalizacao -> deteccao -> risco, atraves da API HTTP real.
 * Reusa o mesmo cenario de referencia de {@code DetectionEndToEndIntegrationTest}
 * ("conta possivelmente comprometida") e confirma que a pontuacao final de
 * RULE-001 chega com os quatro fatores explicitos exigidos por RF-09/RF-11 -
 * ver docs/adr/ADR-015-motor-de-risco.md.
 */
class RiskEndToEndIntegrationTest extends AbstractIntegrationTest {

    private static final String SYNTHETIC_PASSWORD = "Synthetic#Pass123";

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    private String url(String path) {
        return "http://localhost:" + port + path;
    }

    @Test
    void accountCompromisedScenarioProducesExplainableRiskAssessments() {
        TokenResponse tokens = login("synthetic-soc-analyst-01").getBody();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(tokens.accessToken());

        StartRunRequest request = new StartRunRequest(Scenario.ACCOUNT_COMPROMISED.id(), Characters.FERNANDA_LIMA.id(), 6);
        ResponseEntity<RunResponse> response = restTemplate.postForEntity(
                url("/api/v1/simulation/runs"), new HttpEntity<>(request, headers), RunResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        String correlationId = response.getBody().correlationId();

        await().atMost(Duration.ofSeconds(25)).untilAsserted(() -> {
            ResponseEntity<RiskAssessmentResponse[]> assessments = restTemplate.exchange(
                    url("/api/v1/risk/assessments?correlationId=" + correlationId),
                    org.springframework.http.HttpMethod.GET, new HttpEntity<>(headers), RiskAssessmentResponse[].class);

            assertThat(assessments.getStatusCode()).isEqualTo(HttpStatus.OK);
            Set<String> ruleIds = List.of(assessments.getBody()).stream()
                    .map(RiskAssessmentResponse::ruleId).collect(Collectors.toSet());
            assertThat(ruleIds).contains("RULE-001", "RULE-003");
        });

        RiskAssessmentResponse[] assessments = restTemplate.exchange(
                url("/api/v1/risk/assessments?correlationId=" + correlationId),
                org.springframework.http.HttpMethod.GET, new HttpEntity<>(headers), RiskAssessmentResponse[].class).getBody();

        RiskAssessmentResponse rule001Assessment = List.of(assessments).stream()
                .filter(a -> a.ruleId().equals("RULE-001")).findFirst().orElseThrow();

        assertThat(rule001Assessment.score()).isBetween(0, 100);
        assertThat(rule001Assessment.factors()).hasSize(4);
        assertThat(rule001Assessment.factors())
                .extracting(factor -> factor.name())
                .containsExactly("SEVERITY", "MITRE_TACTIC", "VOLUME_EXCEEDANCE", "ACTOR_RECURRENCE");
    }

    private ResponseEntity<TokenResponse> login(String username) {
        return restTemplate.postForEntity(
                url("/api/v1/auth/login"), Map.of("username", username, "password", SYNTHETIC_PASSWORD),
                TokenResponse.class);
    }
}
