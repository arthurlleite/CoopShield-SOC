package com.coopshield.soc.dataprotection.infrastructure.web;

import com.coopshield.soc.dataprotection.TestKeys;
import com.coopshield.soc.dataprotection.application.DataProtectionService;
import com.coopshield.soc.dataprotection.application.DetokenizationService;
import com.coopshield.soc.dataprotection.application.InMemoryDetokenizationRequestLog;
import com.coopshield.soc.dataprotection.application.InMemoryTokenVault;
import com.coopshield.soc.dataprotection.application.RecordingAuditPort;
import com.coopshield.soc.dataprotection.domain.DetokenizationDenialReason;
import com.coopshield.soc.dataprotection.domain.DetokenizationPolicy;
import com.coopshield.soc.dataprotection.domain.SensitiveDataClassifier;
import com.coopshield.soc.sharedkernel.identity.AuthenticatedPrincipal;
import com.coopshield.soc.sharedkernel.identity.Role;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import static java.util.stream.Collectors.toMap;
import static org.assertj.core.api.Assertions.assertThat;

class DataProtectionControllerTest {

    private static final String JUSTIFICATION = "Investigacao do alerta ALR-0099 de exportacao atipica";

    private final InMemoryTokenVault vault = new InMemoryTokenVault();
    private final DataProtectionService protection = new DataProtectionService(new SensitiveDataClassifier(),
            TestKeys.tokenGenerator(), TestKeys.cipher(), vault, Clock.systemUTC());
    private final DataProtectionController controller = new DataProtectionController(
            new DetokenizationService(vault, TestKeys.cipher(), new InMemoryDetokenizationRequestLog(),
                    new RecordingAuditPort(), DetokenizationPolicy.defaults(), Clock.systemUTC()),
            protection);

    private static AuthenticatedPrincipal principal(Role role) {
        return new AuthenticatedPrincipal(UUID.randomUUID(), "synthetic-" + role.name().toLowerCase(), role);
    }

    @Test
    void grantedDetokenizationReturnsValueWithNoStoreHeaders() {
        String token = protection.protect(Map.of("email", "ana@example.com")).get("email");

        ResponseEntity<?> response = controller.detokenize(new DetokenizeRequest(token, JUSTIFICATION, null),
                principal(Role.SOC_ANALYST));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-store");
        assertThat(response.getHeaders().getFirst(HttpHeaders.PRAGMA)).isEqualTo("no-cache");
        DetokenizeResponse body = (DetokenizeResponse) response.getBody();
        assertThat(body.value()).isEqualTo("ana@example.com");
        assertThat(body.type()).isEqualTo("EMAIL");
        assertThat(body.maskedValue()).isEqualTo("a***@e***.com");
        assertThat(body.toString()).doesNotContain("ana@example.com");
    }

    @Test
    void deniedDetokenizationMapsReasonToStatusAndNeverEchoesInput() {
        ResponseEntity<?> response = controller.detokenize(new DetokenizeRequest("ana@example.com", "curta", null),
                principal(Role.SOC_ANALYST));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getHeaders().getCacheControl()).isEqualTo("no-store");
        DataProtectionErrorResponse body = (DataProtectionErrorResponse) response.getBody();
        assertThat(body.error()).isEqualTo("invalid_justification");
        assertThat(body.requestId()).isNotBlank();
        assertThat(body.toString()).doesNotContain("ana@example.com");

        ResponseEntity<?> forbidden = controller.detokenize(new DetokenizeRequest("x", JUSTIFICATION, null),
                principal(Role.EMPLOYEE));
        assertThat(forbidden.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void everyDenialReasonHasADistinctHttpMeaning() {
        assertThat(DataProtectionController.statusFor(DetokenizationDenialReason.ROLE_NOT_ALLOWED)).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(DataProtectionController.statusFor(DetokenizationDenialReason.INVALID_JUSTIFICATION)).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(DataProtectionController.statusFor(DetokenizationDenialReason.INVALID_TOKEN)).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(DataProtectionController.statusFor(DetokenizationDenialReason.INVALID_CORRELATION_ID)).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(DataProtectionController.statusFor(DetokenizationDenialReason.RATE_LIMITED)).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(DataProtectionController.statusFor(DetokenizationDenialReason.TOKEN_NOT_FOUND)).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(DataProtectionController.statusFor(DetokenizationDenialReason.INTEGRITY_FAILURE)).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @Test
    void classifyPreviewReturnsMaskedValuesAndRejectsOversizedInput() {
        ResponseEntity<?> response = controller.classify(new ClassifyRequest(Map.of("cpf", "529.982.247-25")));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        ClassifyResponse body = (ClassifyResponse) response.getBody();
        assertThat(body.dataClassification()).isEqualTo("RESTRICTED");
        assertThat(body.sensitiveFields()).singleElement()
                .satisfies(field -> assertThat(field.maskedValue()).isEqualTo("***.982.247-**"));
        assertThat(body.toString()).doesNotContain("529.982.247-25");
        assertThat(vault.entries).isEmpty();

        Map<String, String> tooMany = IntStream.range(0, 101).boxed().collect(toMap(i -> "f" + i, i -> "v"));
        assertThat(controller.classify(new ClassifyRequest(tooMany)).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(controller.classify(new ClassifyRequest(null)).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void historyEndpointUsesNoStore() {
        assertThat(controller.detokenizations(null, 10).getHeaders().getCacheControl()).isEqualTo("no-store");
    }
}
