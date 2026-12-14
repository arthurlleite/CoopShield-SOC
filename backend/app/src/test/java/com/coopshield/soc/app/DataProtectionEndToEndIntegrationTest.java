package com.coopshield.soc.app;

import com.coopshield.soc.identity.infrastructure.web.TokenResponse;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.junit.jupiter.api.extension.ExtendWith;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * Fase 9 ponta a ponta pela API HTTP real: um evento com CPF, e-mail e
 * cartao sinteticos entra por {@code POST /api/v1/events}, chega em
 * {@code security_events} apenas com tokens, e o token so volta ao valor
 * original por {@code POST /api/v1/data-protection/detokenize} com perfil
 * autorizado e justificativa - sempre auditado. Ver
 * docs/adr/ADR-018-protecao-de-dados-implementacao.md.
 */
@ExtendWith(OutputCaptureExtension.class)
class DataProtectionEndToEndIntegrationTest extends AbstractIntegrationTest {

    private static final String SYNTHETIC_PASSWORD = "Synthetic#Pass123";
    private static final String CPF = "529.982.247-25";
    private static final String EMAIL = "cooperada.sintetica@example.com";
    private static final String CARD = "4111 1111 1111 1111";
    private static final String JUSTIFICATION = "Investigacao do incidente sintetico INC-E2E-0009";

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private MongoTemplate mongoTemplate;

    private String url(String path) {
        return "http://localhost:" + port + path;
    }

    @Test
    void sensitiveEventIsStoredTokenizedAndOnlyAuthorizedRolesDetokenizeWithAudit(CapturedOutput output) {
        HttpHeaders analyst = bearer("synthetic-soc-analyst-01");
        Map<String, Object> event = Map.ofEntries(
                Map.entry("eventType", "data.access.sensitive.exposure"),
                Map.entry("source", "dataprotection-e2e-test"),
                Map.entry("actorUserId", "synthetic-user-e2e-dp"),
                Map.entry("actorRole", "EMPLOYEE"),
                Map.entry("targetResourceType", "customer-record"),
                Map.entry("targetResourceId", "synthetic-record-e2e-dp"),
                Map.entry("action", "QUERY"),
                Map.entry("outcome", "SUCCESS"),
                Map.entry("deviceId", "synthetic-device-e2e-dp"),
                Map.entry("deviceKnown", true),
                Map.entry("sourceIp", "198.51.100.77"),
                Map.entry("metadata", Map.of("customerCpf", CPF, "customerEmail", EMAIL, "note", CARD)));

        ResponseEntity<Map> accepted = restTemplate.postForEntity(url("/api/v1/events"), new HttpEntity<>(event, analyst), Map.class);
        assertThat(accepted.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        String eventId = (String) accepted.getBody().get("eventId");

        await().atMost(Duration.ofSeconds(20)).untilAsserted(() ->
                assertThat(mongoTemplate.exists(Query.query(Criteria.where("_id").is(eventId)), "security_events")).isTrue());
        Document persisted = mongoTemplate.findOne(Query.query(Criteria.where("_id").is(eventId)), Document.class, "security_events");
        assertThat(persisted.toJson()).doesNotContain(CPF).doesNotContain("52998224725").doesNotContain(EMAIL)
                .doesNotContain(CARD).doesNotContain("198.51.100.77");
        assertThat(persisted.getString("dataClassification")).isEqualTo("RESTRICTED");
        String cpfToken = persisted.get("metadata", Document.class).getString("customerCpf");
        assertThat(cpfToken).startsWith("tok_cpf_");

        ResponseEntity<Map> granted = detokenize(analyst, cpfToken, JUSTIFICATION);
        assertThat(granted.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(granted.getHeaders().getCacheControl()).isEqualTo("no-store");
        assertThat(granted.getBody()).containsEntry("value", CPF).containsEntry("type", "CPF")
                .containsEntry("maskedValue", "***.982.247-**").containsEntry("token", cpfToken);

        ResponseEntity<Map> withoutJustification = detokenize(analyst, cpfToken, "curta");
        assertThat(withoutJustification.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(withoutJustification.getBody()).containsEntry("error", "invalid_justification");

        ResponseEntity<Map> employee = detokenize(bearer("synthetic-employee-01"), cpfToken, JUSTIFICATION);
        assertThat(employee.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(employee.getBody()).doesNotContainKey("value");

        ResponseEntity<Map> auditor = detokenize(bearer("synthetic-auditor-01"), cpfToken, JUSTIFICATION);
        assertThat(auditor.getStatusCode()).isEqualTo(HttpStatus.OK);

        List<Document> audits = mongoTemplate.find(Query.query(Criteria.where("eventType")
                .in("DETOKENIZATION_GRANTED", "DETOKENIZATION_DENIED", "AUTHORIZATION_DENIED")), Document.class, "audit_logs");
        assertThat(audits).extracting(d -> d.getString("eventType"))
                .contains("DETOKENIZATION_GRANTED", "DETOKENIZATION_DENIED", "AUTHORIZATION_DENIED");
        assertThat(audits).filteredOn(d -> "AUTHORIZATION_DENIED".equals(d.getString("eventType")))
                .anySatisfy(d -> assertThat(d.get("details", Document.class).getString("path"))
                        .isEqualTo("/api/v1/data-protection/detokenize"));
        assertThat(audits.toString()).doesNotContain(CPF).doesNotContain("52998224725");

        ResponseEntity<List> history = restTemplate.exchange(url("/api/v1/data-protection/detokenizations"),
                HttpMethod.GET, new HttpEntity<>(bearer("synthetic-auditor-01")), List.class);
        assertThat(history.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(history.getBody()).hasSizeGreaterThanOrEqualTo(3);
        assertThat(history.getBody().toString()).doesNotContain(CPF);
        assertThat(restTemplate.exchange(url("/api/v1/data-protection/detokenizations"), HttpMethod.GET,
                new HttpEntity<>(analyst), Map.class).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        assertThat(output.getAll()).doesNotContain(CPF).doesNotContain("52998224725").doesNotContain(EMAIL)
                .doesNotContain(CARD);
    }

    private ResponseEntity<Map> detokenize(HttpHeaders headers, String token, String justification) {
        return restTemplate.postForEntity(url("/api/v1/data-protection/detokenize"),
                new HttpEntity<>(Map.of("token", token, "justification", justification), headers), Map.class);
    }

    private HttpHeaders bearer(String username) {
        TokenResponse tokens = restTemplate.postForEntity(url("/api/v1/auth/login"),
                Map.of("username", username, "password", SYNTHETIC_PASSWORD), TokenResponse.class).getBody();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(tokens.accessToken());
        return headers;
    }
}
