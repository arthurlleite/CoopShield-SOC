package com.coopshield.soc.app;

import com.coopshield.soc.identity.infrastructure.web.TokenResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Auditoria automatizada de logs pela API real: auditor gera o relatorio do
 * conjunto sintetico e baixa todas as exportacoes; gestor do SOC tambem tem
 * acesso; perfis operacionais sao bloqueados (menor privilegio) - ver
 * docs/adr/ADR-016-auditoria-automatizada-de-logs.md.
 */
class LogAuditEndToEndIntegrationTest extends AbstractIntegrationTest {

    private static final String SYNTHETIC_PASSWORD = "Synthetic#Pass123";
    private static final String BASE = "/api/v1/audit/log-audits";

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    private String url(String path) {
        return "http://localhost:" + port + path;
    }

    private HttpHeaders auth(String username) {
        TokenResponse tokens = restTemplate.postForEntity(url("/api/v1/auth/login"),
                Map.of("username", username, "password", SYNTHETIC_PASSWORD), TokenResponse.class).getBody();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(tokens.accessToken());
        return headers;
    }

    @Test
    @SuppressWarnings("unchecked")
    void auditorGeneratesSampleAuditAndDownloadsEveryFormat() {
        HttpHeaders auditor = auth("synthetic-auditor-01");

        ResponseEntity<Map> created = restTemplate.exchange(url(BASE + "/sample"), HttpMethod.POST,
                new HttpEntity<>(auditor), Map.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getBody().get("overallRiskLevel")).isEqualTo("CRITICAL");
        assertThat((Integer) created.getBody().get("findingCount")).isGreaterThanOrEqualTo(14);
        assertThat(created.getBody().get("generatedBy")).isEqualTo("synthetic-auditor-01");
        String id = (String) created.getBody().get("reportId");

        ResponseEntity<Map> report = restTemplate.exchange(url(BASE + "/" + id), HttpMethod.GET,
                new HttpEntity<>(auditor), Map.class);
        assertThat(report.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat((java.util.List<?>) report.getBody().get("records")).isEmpty();
        assertThat((java.util.List<?>) report.getBody().get("actionPlan")).isNotEmpty();

        ResponseEntity<String> html = restTemplate.exchange(url(BASE + "/" + id + "/report.html"), HttpMethod.GET,
                new HttpEntity<>(auditor), String.class);
        assertThat(html.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(html.getHeaders().getFirst("Content-Security-Policy")).contains("default-src 'none'");
        assertThat(html.getBody()).contains("Plano de acao 5W2H").contains("fernanda.lima");

        ResponseEntity<String> csv = restTemplate.exchange(url(BASE + "/" + id + "/records.csv"), HttpMethod.GET,
                new HttpEntity<>(auditor), String.class);
        assertThat(csv.getBody()).contains("data,hora,fuso").contains("mac_origem");

        ResponseEntity<String> ndjson = restTemplate.exchange(url(BASE + "/" + id + "/records.ndjson"),
                HttpMethod.GET, new HttpEntity<>(auditor), String.class);
        assertThat(ndjson.getBody()).contains("\"labels.audit_report_id\":\"" + id + "\"");
    }

    @Test
    @SuppressWarnings("unchecked")
    void socManagerUploadsLogFilesForAudit() {
        HttpHeaders manager = auth("synthetic-soc-manager-01");
        manager.setContentType(MediaType.MULTIPART_FORM_DATA);
        StringBuilder log = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            log.append("{\"@timestamp\":\"2026-12-10T02:2").append(i).append(":00-03:00\",\"event.action\":\"user-login\",")
                    .append("\"event.outcome\":\"failure\",\"user.name\":\"ana\",\"source.ip\":\"203.0.113.9\"}\n");
        }
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("files", new ByteArrayResource(log.toString().getBytes(StandardCharsets.UTF_8)) {
            @Override
            public String getFilename() {
                return "../../etc/vpn auth.jsonl";
            }
        });

        ResponseEntity<Map> created = restTemplate.exchange(url(BASE), HttpMethod.POST,
                new HttpEntity<>(body, manager), Map.class);

        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat((Integer) created.getBody().get("findingCount")).isGreaterThanOrEqualTo(1);
        String id = (String) created.getBody().get("reportId");
        ResponseEntity<Map> report = restTemplate.exchange(url(BASE + "/" + id), HttpMethod.GET,
                new HttpEntity<>(auth("synthetic-soc-manager-01")), Map.class);
        Map<String, Object> source = ((java.util.List<Map<String, Object>>) report.getBody().get("sources")).getFirst();
        assertThat(source.get("name")).as("caminho removido do nome enviado").isEqualTo("vpn_auth.jsonl");
    }

    @Test
    void operationalRolesCannotReadAudits() {
        for (String user : new String[]{"synthetic-employee-01", "synthetic-it-admin-01", "synthetic-soc-analyst-01"}) {
            ResponseEntity<String> response = restTemplate.exchange(url(BASE), HttpMethod.GET,
                    new HttpEntity<>(auth(user)), String.class);
            assertThat(response.getStatusCode()).as(user).isEqualTo(HttpStatus.FORBIDDEN);
        }
        assertThat(restTemplate.getForEntity(url(BASE), String.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void unknownReportIs404() {
        ResponseEntity<String> response = restTemplate.exchange(url(BASE + "/nao-existe"), HttpMethod.GET,
                new HttpEntity<>(auth("synthetic-auditor-01")), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
