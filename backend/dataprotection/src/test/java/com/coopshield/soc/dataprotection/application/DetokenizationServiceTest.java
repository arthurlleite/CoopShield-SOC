package com.coopshield.soc.dataprotection.application;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.coopshield.soc.audit.domain.AuditEvent;
import com.coopshield.soc.audit.domain.AuditEventType;
import com.coopshield.soc.dataprotection.TestKeys;
import com.coopshield.soc.dataprotection.domain.DetokenizationDenialReason;
import com.coopshield.soc.dataprotection.domain.DetokenizationOutcome;
import com.coopshield.soc.dataprotection.domain.DetokenizationPolicy;
import com.coopshield.soc.dataprotection.domain.SensitiveDataClassifier;
import com.coopshield.soc.dataprotection.domain.SensitiveDataType;
import com.coopshield.soc.sharedkernel.identity.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DetokenizationServiceTest {

    private static final String CPF = "529.982.247-25";
    private static final String JUSTIFICATION = "Investigacao do incidente INC-2026-0042 (fraude em conta)";

    private final InMemoryTokenVault vault = new InMemoryTokenVault();
    private final ValueCipher cipher = TestKeys.cipher();
    private final InMemoryDetokenizationRequestLog requestLog = new InMemoryDetokenizationRequestLog();
    private final RecordingAuditPort audit = new RecordingAuditPort();
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-14T10:00:00Z"));
    private final DetokenizationService service = new DetokenizationService(vault, cipher, requestLog, audit,
            new DetokenizationPolicy(20, 500, 3, Duration.ofHours(1)), clock);

    private ListAppender<ILoggingEvent> logs;
    private String cpfToken;

    @BeforeEach
    void setUp() {
        DataProtectionService protection = new DataProtectionService(new SensitiveDataClassifier(),
                TestKeys.tokenGenerator(), cipher, vault, clock);
        cpfToken = protection.protect(Map.of("metadata.customerCpf", CPF)).get("metadata.customerCpf");
        logs = new ListAppender<>();
        logs.start();
        ((Logger) LoggerFactory.getLogger(DetokenizationService.class)).addAppender(logs);
    }

    @AfterEach
    void tearDown() {
        ((Logger) LoggerFactory.getLogger(DetokenizationService.class)).detachAppender(logs);
    }

    private DetokenizationResult request(Role role, String token, String justification, String correlationId) {
        return service.detokenize(new DetokenizationCommand("synthetic-user", role, token, justification, correlationId));
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"SOC_ANALYST", "SOC_MANAGER", "AUDITOR"})
    void authorizedRolesWithJustificationRecoverTheOriginalAndAreAudited(Role role) {
        String correlationId = UUID.randomUUID().toString();

        DetokenizationResult result = request(role, cpfToken, JUSTIFICATION, correlationId);

        assertThat(result.outcome()).isEqualTo(DetokenizationOutcome.GRANTED);
        assertThat(result.value()).isEqualTo(CPF);
        assertThat(result.type()).isEqualTo(SensitiveDataType.CPF);
        assertThat(result.maskedValue()).isEqualTo("***.982.247-**");
        assertThat(result.toString()).doesNotContain(CPF);

        AuditEvent event = audit.events.getFirst();
        assertThat(event.eventType()).isEqualTo(AuditEventType.DETOKENIZATION_GRANTED);
        assertThat(event.actor()).isEqualTo("synthetic-user");
        assertThat(event.details()).containsEntry("token", cpfToken).containsEntry("actorRole", role.name())
                .containsEntry("justification", JUSTIFICATION).containsEntry("outcome", "GRANTED")
                .containsEntry("tokenType", "CPF").containsEntry("correlationId", correlationId)
                .containsEntry("requestId", result.requestId().toString());
        assertThat(requestLog.records).singleElement()
                .satisfies(r -> assertThat(r.outcome()).isEqualTo(DetokenizationOutcome.GRANTED));
        assertNoClearValueOutsideTheResult();
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"EMPLOYEE", "BRANCH_MANAGER", "IT_ADMIN"})
    void otherRolesAreDeniedAndAudited(Role role) {
        DetokenizationResult result = request(role, cpfToken, JUSTIFICATION, null);

        assertDenied(result, DetokenizationDenialReason.ROLE_NOT_ALLOWED);
    }

    @Test
    void missingRoleIsDenied() {
        assertDenied(request(null, cpfToken, JUSTIFICATION, null), DetokenizationDenialReason.ROLE_NOT_ALLOWED);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "curta", "  dezenove caracter  "})
    void missingBlankOrShortJustificationIsDenied(String justification) {
        assertDenied(request(Role.SOC_ANALYST, cpfToken, justification, null),
                DetokenizationDenialReason.INVALID_JUSTIFICATION);
    }

    @Test
    void malformedTokenIsDeniedAndAnAccidentalClearValueInTheTokenFieldIsRedacted() {
        DetokenizationResult result = request(Role.SOC_ANALYST, CPF, JUSTIFICATION, null);

        assertDenied(result, DetokenizationDenialReason.INVALID_TOKEN);
        assertThat(result.token()).doesNotContain(CPF);
        assertThat(audit.events.getFirst().details().get("token")).isEqualTo("***.982.247-**");
    }

    @Test
    void unknownTokenIsDeniedAsNotFound() {
        String unknown = "tok_cpf_" + "Z".repeat(32);

        assertDenied(request(Role.SOC_MANAGER, unknown, JUSTIFICATION, null), DetokenizationDenialReason.TOKEN_NOT_FOUND);
    }

    @Test
    void invalidCorrelationIdIsDenied() {
        assertDenied(request(Role.AUDITOR, cpfToken, JUSTIFICATION, "not-a-uuid"),
                DetokenizationDenialReason.INVALID_CORRELATION_ID);
    }

    @Test
    void tamperedVaultEntryIsDeniedAsIntegrityFailure() {
        VaultEntry entry = vault.entries.get(cpfToken);
        byte[] bytes = Base64.getDecoder().decode(entry.value().ciphertext());
        bytes[bytes.length - 1] ^= 0x01;
        vault.entries.put(cpfToken, new VaultEntry(cpfToken, entry.type(), new EncryptedValue(entry.value().keyId(),
                entry.value().iv(), Base64.getEncoder().encodeToString(bytes)), entry.createdAt()));

        assertDenied(request(Role.SOC_ANALYST, cpfToken, JUSTIFICATION, null), DetokenizationDenialReason.INTEGRITY_FAILURE);
    }

    @Test
    void justificationContainingSensitiveDataIsStoredRedacted() {
        request(Role.SOC_ANALYST, cpfToken, "Confirmar se o cliente " + CPF + " abriu a contestacao", null);

        assertThat(audit.events.getFirst().details().get("justification"))
                .doesNotContain(CPF).contains("***.982.247-**");
        assertThat(requestLog.records.getFirst().justification()).doesNotContain(CPF);
    }

    @Test
    void rateLimitPerActorBlocksWithinTheWindowAndReleasesAfterIt() {
        for (int i = 0; i < 3; i++) {
            assertThat(request(Role.SOC_ANALYST, cpfToken, JUSTIFICATION, null).granted()).isTrue();
        }

        assertDenied(request(Role.SOC_ANALYST, cpfToken, JUSTIFICATION, null), DetokenizationDenialReason.RATE_LIMITED);
        assertDenied(request(Role.SOC_ANALYST, cpfToken, JUSTIFICATION, null), DetokenizationDenialReason.RATE_LIMITED);
        assertThat(service.detokenize(new DetokenizationCommand("another-user", Role.SOC_ANALYST, cpfToken,
                JUSTIFICATION, null)).granted()).isTrue();

        clock.advance(Duration.ofMinutes(61));
        assertThat(request(Role.SOC_ANALYST, cpfToken, JUSTIFICATION, null).granted()).isTrue();
        assertThat(audit.events).hasSize(7);
    }

    @Test
    void historyIsNewestFirstAndBoundedAndNeverCarriesTheValue() {
        request(Role.SOC_ANALYST, cpfToken, JUSTIFICATION, null);
        clock.advance(Duration.ofMinutes(1));
        request(Role.EMPLOYEE, cpfToken, JUSTIFICATION, null);

        assertThat(service.recent(null, 10)).extracting(DetokenizationRecord::outcome)
                .containsExactly(DetokenizationOutcome.DENIED, DetokenizationOutcome.GRANTED);
        assertThat(service.recent("synthetic-user", 0)).hasSize(1);
        assertThat(service.recent("nobody", 10)).isEmpty();
        assertThat(service.recent(null, 10).toString()).doesNotContain(CPF);
    }

    private void assertDenied(DetokenizationResult result, DetokenizationDenialReason reason) {
        assertThat(result.outcome()).isEqualTo(DetokenizationOutcome.DENIED);
        assertThat(result.reason()).isEqualTo(reason);
        assertThat(result.value()).isNull();
        AuditEvent event = audit.events.getLast();
        assertThat(event.eventType()).isEqualTo(AuditEventType.DETOKENIZATION_DENIED);
        assertThat(event.details()).containsEntry("reason", reason.name()).containsEntry("outcome", "DENIED");
        assertThat(requestLog.records.getLast().reason()).isEqualTo(reason);
        assertNoClearValueOutsideTheResult();
    }

    private void assertNoClearValueOutsideTheResult() {
        String digits = CPF.replaceAll("\\D", "");
        assertThat(audit.events.toString()).doesNotContain(CPF).doesNotContain(digits);
        assertThat(requestLog.records.toString()).doesNotContain(CPF).doesNotContain(digits);
        assertThat(logs.list).extracting(ILoggingEvent::getFormattedMessage)
                .noneMatch(message -> message.contains(CPF) || message.contains(digits));
    }

    private static final class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
