package com.coopshield.soc.app;

import com.coopshield.soc.alert.application.AlertService;
import com.coopshield.soc.alert.domain.Alert;
import com.coopshield.soc.alert.domain.AlertCandidate;
import com.coopshield.soc.alert.domain.AlertRiskFactor;
import com.coopshield.soc.alert.domain.AlertSeverity;
import com.coopshield.soc.identity.infrastructure.web.TokenResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fase 8 pela API HTTP real, com JWT: RBAC das rotas do SOC (analista e
 * gestor permitidos; colaborador e auditor negados, exceto a leitura das
 * metricas pelo auditor), ciclo de vida de alerta e incidente, playbook
 * simulado, encerramento de incidente critico exigindo SOC_MANAGER e os
 * codigos 400/404/409. Os alertas sao criados pelo proprio
 * {@link AlertService} (mesmo caminho do consumidor de
 * {@code security.risk-scores}), para nao depender da deteccao assincrona.
 * Usa o contexto compartilhado de {@link AbstractIntegrationTest}, sem
 * propriedades adicionais.
 */
class SocOperationsIntegrationTest extends AbstractIntegrationTest {

    private static final String SYNTHETIC_PASSWORD = "Synthetic#Pass123";

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private AlertService alertService;

    private String url(String path) {
        return "http://localhost:" + port + path;
    }

    private String tokenFor(String username) {
        TokenResponse tokens = restTemplate.postForEntity(url("/api/v1/auth/login"),
                Map.of("username", username, "password", SYNTHETIC_PASSWORD), TokenResponse.class).getBody();
        return tokens.accessToken();
    }

    private HttpHeaders auth(String token) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return headers;
    }

    private ResponseEntity<Map> get(String path, String token) {
        return restTemplate.exchange(url(path), HttpMethod.GET, new HttpEntity<>(auth(token)), Map.class);
    }

    private ResponseEntity<List> getList(String path, String token) {
        return restTemplate.exchange(url(path), HttpMethod.GET, new HttpEntity<>(auth(token)), List.class);
    }

    private ResponseEntity<Map> send(HttpMethod method, String path, Object body, String token) {
        return restTemplate.exchange(url(path), method, new HttpEntity<>(body, auth(token)), Map.class);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        return (Map<String, Object>) value;
    }

    private Alert syntheticAlert(AlertSeverity severity, int score) {
        return alertService.ingest(new AlertCandidate(UUID.randomUUID(), UUID.randomUUID(), "RULE-001",
                "Multiplas falhas de login seguidas de sucesso", "synthetic-user-01", UUID.randomUUID().toString(),
                severity, "Credential Access", "T1110 - Brute Force", "playbook-conta-possivelmente-comprometida",
                score, List.of(new AlertRiskFactor("SEVERITY", 45, "Severidade (+45)")),
                List.of(UUID.randomUUID().toString()), Instant.now().minusSeconds(3)));
    }

    @Test
    void socRoutesAreRestrictedToSocRolesAndMetricsAreReadableByTheAuditor() {
        Alert alert = syntheticAlert(AlertSeverity.MEDIUM, 40);
        String employee = tokenFor("synthetic-employee-01");
        String auditor = tokenFor("synthetic-auditor-01");

        assertThat(get("/api/v1/soc/alerts", null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(get("/api/v1/soc/alerts", employee).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(get("/api/v1/soc/alerts", auditor).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(send(HttpMethod.POST, "/api/v1/soc/alerts/" + alert.alertId() + "/transitions",
                Map.of("targetStatus", "ACKNOWLEDGED"), auditor).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(get("/api/v1/soc/incidents", employee).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(get("/api/v1/soc/playbooks", auditor).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(get("/api/v1/soc/metrics", employee).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        assertThat(get("/api/v1/soc/metrics", auditor).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(getList("/api/v1/soc/alerts", tokenFor("synthetic-soc-analyst-01")).getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(getList("/api/v1/soc/alerts", tokenFor("synthetic-soc-manager-01")).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    void alertAndIncidentLifecycleThroughTheApi() {
        String analyst = tokenFor("synthetic-soc-analyst-01");
        String manager = tokenFor("synthetic-soc-manager-01");
        Alert alert = syntheticAlert(AlertSeverity.CRITICAL, 90);
        String alertPath = "/api/v1/soc/alerts/" + alert.alertId();

        assertThat(get(alertPath, analyst).getBody()).containsEntry("status", "NEW").containsEntry("priority", "P1");
        assertThat(get("/api/v1/soc/alerts/not-a-uuid", analyst).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(get("/api/v1/soc/alerts/" + UUID.randomUUID(), analyst).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(send(HttpMethod.POST, alertPath + "/transitions", Map.of("targetStatus", "RESOLVED",
                "reason", "x"), analyst).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(send(HttpMethod.POST, alertPath + "/transitions", Map.of("targetStatus", "INEXISTENTE"),
                analyst).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(send(HttpMethod.POST, alertPath + "/transitions", Map.of(), analyst).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        ResponseEntity<Map> acknowledged = send(HttpMethod.POST, alertPath + "/transitions",
                Map.of("targetStatus", "ACKNOWLEDGED"), analyst);
        assertThat(acknowledged.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(acknowledged.getBody()).containsEntry("status", "ACKNOWLEDGED");
        assertThat((List<?>) acknowledged.getBody().get("history")).singleElement()
                .satisfies(entry -> assertThat(asMap(entry)).containsEntry("actor", "synthetic-soc-analyst-01"));

        assertThat(send(HttpMethod.PUT, alertPath + "/assignee", Map.of("assignee", "synthetic-soc-analyst-01"),
                analyst).getBody()).containsEntry("assignee", "synthetic-soc-analyst-01");

        ResponseEntity<Map> created = send(HttpMethod.POST, "/api/v1/soc/incidents",
                Map.of("alertIds", List.of(alert.alertId().toString())), analyst);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody()).containsEntry("severity", "CRITICAL").containsEntry("status", "OPEN")
                .containsEntry("recommendedPlaybookId", "playbook-conta-possivelmente-comprometida");
        String incidentPath = "/api/v1/soc/incidents/" + created.getBody().get("incidentId");
        assertThat(get(alertPath, analyst).getBody()).containsEntry("status", "ESCALATED");
        assertThat(send(HttpMethod.POST, "/api/v1/soc/incidents",
                Map.of("alertIds", List.of(alert.alertId().toString())), analyst).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
        assertThat(send(HttpMethod.POST, "/api/v1/soc/incidents", Map.of("alertIds", List.of()), analyst)
                .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        assertThat(send(HttpMethod.POST, incidentPath + "/transitions", Map.of("targetStatus", "INVESTIGATING"),
                analyst).getBody()).containsEntry("status", "INVESTIGATING");
        assertThat(send(HttpMethod.POST, incidentPath + "/transitions", Map.of("targetStatus", "RECOVERED"),
                analyst).getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        ResponseEntity<List> recommendations = getList(incidentPath + "/playbook-recommendations", analyst);
        assertThat(recommendations.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(asMap(recommendations.getBody().get(0)))
                .containsEntry("playbookId", "playbook-conta-possivelmente-comprometida");

        ResponseEntity<Map> executed = send(HttpMethod.POST, incidentPath + "/playbook-executions",
                Map.of("playbookId", "playbook-conta-possivelmente-comprometida", "stepId", "revogar-sessoes"),
                analyst);
        assertThat(executed.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat((List<?>) executed.getBody().get("playbookExecutions")).singleElement()
                .satisfies(e -> assertThat(asMap(e)).containsEntry("simulated", true));
        assertThat(send(HttpMethod.POST, incidentPath + "/playbook-executions",
                Map.of("playbookId", "playbook-inexistente", "stepId", "x"), analyst).getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);

        assertThat(send(HttpMethod.POST, incidentPath + "/notes", Map.of("text", "Titular contatado"), analyst)
                .getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(send(HttpMethod.POST, incidentPath + "/notes", Map.of("text", " "), analyst).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);

        Map<String, Object> closure = Map.of("targetStatus", "CLOSED", "classification", "FALSE_POSITIVE",
                "resolutionSummary", "Acesso legitimo confirmado pelo titular");
        assertThat(send(HttpMethod.POST, incidentPath + "/transitions", closure, analyst).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        ResponseEntity<Map> closed = send(HttpMethod.POST, incidentPath + "/transitions", closure, manager);
        assertThat(closed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(closed.getBody()).containsEntry("status", "CLOSED").containsEntry("classification",
                "FALSE_POSITIVE");
        assertThat(get(alertPath, analyst).getBody()).containsEntry("status", "RESOLVED");

        Map<String, Object> metrics = asMap(get("/api/v1/soc/metrics", manager).getBody());
        assertThat(metrics).containsKeys("activeAlerts", "activeAlertsByStatus", "openIncidentsBySeverity",
                "criticalOpenIncidents", "mttd", "mtta", "mttr");
        assertThat(asMap(metrics.get("mttr"))).containsKey("sampleSize");
        assertThat(getList("/api/v1/soc/playbooks", analyst).getBody()).hasSize(7);
    }
}
