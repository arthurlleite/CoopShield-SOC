package com.coopshield.soc.eventnormalization.application;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.coopshield.soc.dataprotection.application.DataProtectionService;
import com.coopshield.soc.dataprotection.application.TokenVault;
import com.coopshield.soc.dataprotection.application.VaultEntry;
import com.coopshield.soc.dataprotection.domain.SensitiveDataClassifier;
import com.coopshield.soc.dataprotection.domain.SensitiveDataType;
import com.coopshield.soc.dataprotection.domain.TokenFormat;
import com.coopshield.soc.dataprotection.infrastructure.crypto.AesGcmValueCipher;
import com.coopshield.soc.dataprotection.infrastructure.crypto.HmacSha256TokenGenerator;
import com.coopshield.soc.eventnormalization.domain.EventNormalizationException;
import com.coopshield.soc.sharedkernel.event.DataClassification;
import com.coopshield.soc.sharedkernel.event.EventEnvelope;
import com.coopshield.soc.sharedkernel.event.Outcome;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventNormalizationServiceTest {

    private static final String CPF = "529.982.247-25";
    private static final String EMAIL = "ana.souza@example.com";
    private static final String CARD = "4111 1111 1111 1111";

    @Mock
    private NormalizedEventRepository repository;
    @Mock
    private NormalizedEventPublisher publisher;

    private final Map<String, VaultEntry> vaultEntries = new ConcurrentHashMap<>();
    private EventNormalizationService service;
    private ListAppender<ILoggingEvent> logs;
    private Level previousLevel;

    @BeforeEach
    void setUp() {
        TokenVault vault = new TokenVault() {
            @Override
            public boolean contains(String token) {
                return vaultEntries.containsKey(token);
            }

            @Override
            public void storeIfAbsent(VaultEntry entry) {
                vaultEntries.putIfAbsent(entry.token(), entry);
            }

            @Override
            public Optional<VaultEntry> find(String token) {
                return Optional.ofNullable(vaultEntries.get(token));
            }
        };
        byte[] tokenKey = new byte[32];
        Arrays.fill(tokenKey, (byte) 3);
        byte[] encryptionKey = new byte[32];
        Arrays.fill(encryptionKey, (byte) 5);
        DataProtectionService dataProtection = new DataProtectionService(new SensitiveDataClassifier(),
                new HmacSha256TokenGenerator(tokenKey),
                new AesGcmValueCipher("test", Map.of("test", encryptionKey), new SecureRandom()),
                vault, Clock.systemUTC());
        service = new EventNormalizationService(repository, publisher, dataProtection);

        Logger root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        logs = new ListAppender<>();
        logs.start();
        root.addAppender(logs);
        Logger serviceLogger = (Logger) LoggerFactory.getLogger(EventNormalizationService.class);
        previousLevel = serviceLogger.getLevel();
        serviceLogger.setLevel(Level.DEBUG);
    }

    @AfterEach
    void tearDown() {
        ((Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME)).detachAppender(logs);
        ((Logger) LoggerFactory.getLogger(EventNormalizationService.class)).setLevel(previousLevel);
    }

    private void normalize(String targetResourceId, Map<String, String> metadata) {
        service.normalize(
                UUID.randomUUID().toString(), "1.0", "data.access.sensitive.exposure",
                Instant.parse("2026-12-14T12:00:00Z"), "core-banking",
                "synthetic-user-01", "EMPLOYEE", "synthetic-branch-001", "customer-record", targetResourceId,
                "QUERY", "SUCCESS", "synthetic-device-01", true, "203.0.113.10", "synthetic-region",
                UUID.randomUUID().toString(), metadata);
    }

    private EventEnvelope persisted() {
        ArgumentCaptor<EventEnvelope> captor = ArgumentCaptor.forClass(EventEnvelope.class);
        verify(repository).saveIfAbsent(captor.capture());
        return captor.getValue();
    }

    @Test
    void hashesSourceIpKeepsInternalClassificationAndPublishesWhenNoSensitiveDataIsPresent() {
        when(repository.saveIfAbsent(any())).thenReturn(true);

        service.normalize(
                UUID.randomUUID().toString(), "1.0", "authentication.login.failure",
                Instant.parse("2026-08-24T12:00:00Z"), "identity-service",
                "synthetic-user-01", "EMPLOYEE", "synthetic-branch-001", "account", "synthetic-account-01",
                "LOGIN", "FAILURE", "synthetic-device-01", false, "203.0.113.10", "synthetic-region",
                UUID.randomUUID().toString(), Map.of("hourOfDay", "03", "httpStatus", "401"));

        EventEnvelope envelope = persisted();
        assertThat(envelope.networkContext().ipHash()).isNotEqualTo("203.0.113.10");
        assertThat(envelope.networkContext().ipHash()).isEqualTo(IpHasher.hash("203.0.113.10"));
        assertThat(envelope.dataClassification()).isEqualTo(DataClassification.INTERNAL);
        assertThat(envelope.outcome()).isEqualTo(Outcome.FAILURE);
        assertThat(envelope.actor().userId()).isEqualTo("synthetic-user-01");
        assertThat(envelope.target().resourceId()).isEqualTo("synthetic-account-01");
        assertThat(envelope.metadata()).containsEntry("hourOfDay", "03").containsEntry("httpStatus", "401");
        assertThat(vaultEntries).isEmpty();

        verify(publisher).publish(envelope);
    }

    @Test
    void tokenizesSensitiveMetadataAndIdentifiersBeforePersistingAndPublishing() {
        when(repository.saveIfAbsent(any())).thenReturn(true);

        normalize(EMAIL, Map.of("customerCpf", CPF, "note", CARD, "recordCount", "5000"));

        EventEnvelope envelope = persisted();
        assertThat(envelope.dataClassification()).isEqualTo(DataClassification.RESTRICTED);
        assertThat(TokenFormat.typeOf(envelope.metadata().get("customerCpf"))).contains(SensitiveDataType.CPF);
        assertThat(TokenFormat.typeOf(envelope.metadata().get("note"))).contains(SensitiveDataType.PAYMENT_CARD);
        assertThat(TokenFormat.typeOf(envelope.target().resourceId())).contains(SensitiveDataType.EMAIL);
        assertThat(envelope.metadata()).containsEntry("recordCount", "5000");
        assertThat(envelope.toString()).doesNotContain(CPF).doesNotContain(EMAIL).doesNotContain("4111");
        assertThat(vaultEntries).hasSize(3);

        verify(publisher).publish(envelope);
    }

    @Test
    void sameSensitiveValueYieldsTheSameTokenAcrossEventsSoDetectionCanStillCorrelate() {
        when(repository.saveIfAbsent(any())).thenReturn(true);

        normalize("synthetic-record-01", Map.of("customerCpf", CPF));
        normalize("synthetic-record-02", Map.of("cpf", "52998224725"));

        ArgumentCaptor<EventEnvelope> captor = ArgumentCaptor.forClass(EventEnvelope.class);
        verify(repository, org.mockito.Mockito.times(2)).saveIfAbsent(captor.capture());
        assertThat(captor.getAllValues().get(0).metadata().get("customerCpf"))
                .isEqualTo(captor.getAllValues().get(1).metadata().get("cpf"));
    }

    @Test
    void sensitiveValuesNeverReachTheLogsWhileProcessing() {
        when(repository.saveIfAbsent(any())).thenReturn(true);

        normalize(EMAIL, Map.of("customerCpf", CPF, "note", CARD));

        assertThat(logs.list).isNotEmpty();
        assertThat(logs.list).extracting(ILoggingEvent::getFormattedMessage).allSatisfy(message -> assertThat(message)
                .doesNotContain(CPF).doesNotContain("52998224725").doesNotContain(EMAIL).doesNotContain(CARD));
    }

    @Test
    void doesNotRepublishWhenEventWasAlreadyPersisted() {
        when(repository.saveIfAbsent(any())).thenReturn(false);

        service.normalize(
                UUID.randomUUID().toString(), "1.0", "authentication.login.failure",
                Instant.parse("2026-08-24T12:00:00Z"), "identity-service",
                "synthetic-user-01", "EMPLOYEE", null, "account", "synthetic-account-01",
                "LOGIN", "FAILURE", "synthetic-device-01", false, "203.0.113.10", null,
                UUID.randomUUID().toString(), null);

        verify(publisher, never()).publish(any());
    }

    @Test
    void rejectsMissingRequiredFieldsWithoutPersistingOrPublishing() {
        assertThatThrownBy(() -> service.normalize(
                null, "1.0", "", null, "",
                "", "", null, "", "",
                "", "not-an-outcome", "", false, "", null,
                "not-a-uuid", null))
                .isInstanceOf(EventNormalizationException.class)
                .satisfies(e -> assertThat(((EventNormalizationException) e).violations()).hasSizeGreaterThan(5));

        verify(repository, never()).saveIfAbsent(any());
        verify(publisher, never()).publish(any());
        assertThat(vaultEntries).isEmpty();
    }

    @Test
    void violationMessagesRedactSensitiveValuesSentInTheWrongField() {
        assertThatThrownBy(() -> service.normalize(
                UUID.randomUUID().toString(), "1.0", "x", Instant.now(), "s",
                "u", "EMPLOYEE", null, "t", "r", "a", "SUCCESS", "d", true, "203.0.113.1", null,
                CPF, Map.of()))
                .isInstanceOf(EventNormalizationException.class)
                .satisfies(e -> assertThat(e.getMessage() + ((EventNormalizationException) e).violations())
                        .doesNotContain(CPF).contains("correlationId is invalid"));
    }
}
