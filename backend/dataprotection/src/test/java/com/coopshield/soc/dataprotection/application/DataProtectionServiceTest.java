package com.coopshield.soc.dataprotection.application;

import com.coopshield.soc.dataprotection.TestKeys;
import com.coopshield.soc.dataprotection.domain.DetectionMethod;
import com.coopshield.soc.dataprotection.domain.SensitiveDataClassifier;
import com.coopshield.soc.dataprotection.domain.SensitiveDataType;
import com.coopshield.soc.dataprotection.domain.TokenFormat;
import com.coopshield.soc.sharedkernel.event.DataClassification;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DataProtectionServiceTest {

    private final InMemoryTokenVault vault = new InMemoryTokenVault();
    private final ValueCipher cipher = TestKeys.cipher();
    private final DataProtectionService service = new DataProtectionService(new SensitiveDataClassifier(),
            TestKeys.tokenGenerator(), cipher, vault, Clock.fixed(Instant.parse("2026-12-14T10:00:00Z"), ZoneOffset.UTC));

    private static Map<String, String> sample() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("actor.userId", "synthetic-user-01");
        fields.put("target.resourceId", "synthetic-account-01");
        fields.put("metadata.customerCpf", "529.982.247-25");
        fields.put("metadata.customerEmail", "ana.souza@example.com");
        fields.put("metadata.note", "4111 1111 1111 1111");
        fields.put("metadata.httpStatus", "403");
        return fields;
    }

    @Test
    void replacesOnlySensitiveValuesByTokensAndClassifiesTheEvent() {
        ProtectedFields result = service.protect(sample());

        assertThat(result.classification()).isEqualTo(DataClassification.RESTRICTED);
        assertThat(result.get("actor.userId")).isEqualTo("synthetic-user-01");
        assertThat(result.get("target.resourceId")).isEqualTo("synthetic-account-01");
        assertThat(result.get("metadata.httpStatus")).isEqualTo("403");
        assertThat(TokenFormat.typeOf(result.get("metadata.customerCpf"))).contains(SensitiveDataType.CPF);
        assertThat(TokenFormat.typeOf(result.get("metadata.customerEmail"))).contains(SensitiveDataType.EMAIL);
        assertThat(TokenFormat.typeOf(result.get("metadata.note"))).contains(SensitiveDataType.PAYMENT_CARD);
        assertThat(result.sensitiveFields()).extracting(f -> f.detectedBy())
                .containsExactly(DetectionMethod.FIELD_NAME, DetectionMethod.FIELD_NAME, DetectionMethod.VALUE_PATTERN);
        assertThat(result.values().toString())
                .doesNotContain("529.982.247-25").doesNotContain("ana.souza@example.com").doesNotContain("4111");
    }

    @Test
    void storesTheOriginalOnlyEncryptedAndBoundToTheToken() {
        ProtectedFields result = service.protect(sample());
        String token = result.get("metadata.customerCpf");

        VaultEntry entry = vault.find(token).orElseThrow();
        assertThat(entry.type()).isEqualTo(SensitiveDataType.CPF);
        assertThat(entry.createdAt()).isEqualTo(Instant.parse("2026-12-14T10:00:00Z"));
        assertThat(entry.value().ciphertext()).doesNotContain("529");
        assertThat(cipher.decrypt(entry.value(), token)).isEqualTo("529.982.247-25");
    }

    @Test
    void equivalentValuesShareTheSameTokenAndTheFirstStoredValueIsKept() {
        String formatted = service.protect(Map.of("metadata.cpf", "529.982.247-25")).get("metadata.cpf");
        VaultEntry stored = vault.find(formatted).orElseThrow();
        String digitsOnly = service.protect(Map.of("metadata.documento", "52998224725")).get("metadata.documento");

        assertThat(digitsOnly).isEqualTo(formatted);
        assertThat(vault.entries).hasSize(1);
        assertThat(vault.find(formatted).orElseThrow()).isSameAs(stored);
    }

    @Test
    void protectingAlreadyProtectedFieldsIsIdempotent() {
        ProtectedFields first = service.protect(sample());
        ProtectedFields second = service.protect(first.values());

        assertThat(second.values()).isEqualTo(first.values());
        assertThat(second.classification()).isEqualTo(DataClassification.INTERNAL);
    }

    @Test
    void eventWithoutSensitiveDataStaysInternalAndTouchesNoVault() {
        ProtectedFields result = service.protect(Map.of("metadata.hourOfDay", "03", "metadata.recordCount", "5000"));

        assertThat(result.classification()).isEqualTo(DataClassification.INTERNAL);
        assertThat(result.sensitiveFields()).isEmpty();
        assertThat(vault.entries).isEmpty();
        assertThat(service.protect(null).values()).isEmpty();
    }

    @Test
    void previewReturnsMaskedValuesOnlyAndDoesNotWriteTheVault() {
        ClassificationPreview preview = service.preview(Map.of("cpf", "529.982.247-25"));

        assertThat(preview.classification()).isEqualTo(DataClassification.RESTRICTED);
        assertThat(preview.sensitiveFields()).singleElement().satisfies(field -> {
            assertThat(field.maskedValue()).isEqualTo("***.982.247-**");
            assertThat(field.rule()).isEqualTo("field-name:cpf");
        });
        assertThat(vault.entries).isEmpty();
    }
}
