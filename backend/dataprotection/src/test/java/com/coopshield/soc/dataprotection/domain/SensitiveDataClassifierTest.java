package com.coopshield.soc.dataprotection.domain;

import com.coopshield.soc.sharedkernel.event.DataClassification;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SensitiveDataClassifierTest {

    private final SensitiveDataClassifier classifier = new SensitiveDataClassifier();

    @ParameterizedTest
    @CsvSource({
            "metadata.customerCpf, 529.982.247-25, CPF",
            "metadata.cpf, 000, CPF",
            "metadata.cnpj, 11.222.333/0001-81, CNPJ",
            "metadata.email, ana@example.com, EMAIL",
            "metadata.telefone, 11912345678, PHONE",
            "metadata.cardNumber, 4111111111111111, PAYMENT_CARD",
            "metadata.numero_conta, 12345-6, BANK_ACCOUNT",
            "metadata.agencia, 0001, BANK_BRANCH",
            "metadata.chavePix, ana@example.com, PIX_KEY",
            "metadata.customerName, Maria da Silva, PERSON_NAME",
            "metadata.cardHolderName, Maria da Silva, PERSON_NAME",
            "metadata.clientIp, 203.0.113.10, IP_ADDRESS"
    })
    void recognizesSensitiveFieldsByName(String path, String value, SensitiveDataType expected) {
        SensitiveField field = classifier.detect(path, value).orElseThrow();

        assertThat(field.type()).isEqualTo(expected);
        assertThat(field.detectedBy()).isEqualTo(DetectionMethod.FIELD_NAME);
        assertThat(field.rule()).isEqualTo("field-name:" + expected.tokenCode());
    }

    @ParameterizedTest
    @CsvSource({
            "metadata.note, 529.982.247-25, CPF",
            "metadata.note, 52998224725, CPF",
            "target.resourceId, 11.222.333/0001-81, CNPJ",
            "actor.userId, Ana.Souza@Example.com, EMAIL",
            "metadata.note, 4111 1111 1111 1111, PAYMENT_CARD",
            "metadata.note, (11) 91234-5678, PHONE",
            "metadata.note, +55 11 912345678, PHONE",
            "metadata.origin, 198.51.100.7, IP_ADDRESS"
    })
    void recognizesSensitiveValuesByPatternWhenFieldNameSaysNothing(String path, String value, SensitiveDataType expected) {
        SensitiveField field = classifier.detect(path, value).orElseThrow();

        assertThat(field.type()).isEqualTo(expected);
        assertThat(field.detectedBy()).isEqualTo(DetectionMethod.VALUE_PATTERN);
    }

    @ParameterizedTest
    @CsvSource({
            "metadata.hourOfDay, 03",
            "metadata.httpStatus, 401",
            "metadata.recordCount, 5000",
            "metadata.outOfPattern, true",
            "metadata.fieldType, synthetic-customer-id",
            "metadata.note, 529.982.247-26",
            "metadata.note, 4111 1111 1111 1112",
            "metadata.note, 912345678",
            "metadata.username, synthetic-soc-analyst-01",
            "metadata.hostname, ws-0042",
            "target.resourceId, synthetic-account-1a2b3c4d",
            "metadata.version, 1.2.3.4.5"
    })
    void leavesNonSensitiveFieldsUsedByDetectionRulesUntouched(String path, String value) {
        assertThat(classifier.detect(path, value)).isEmpty();
    }

    @Test
    void ignoresBlankValuesAndValuesThatAreAlreadyTokens() {
        assertThat(classifier.detect("metadata.cpf", " ")).isEmpty();
        assertThat(classifier.detect("metadata.cpf", null)).isEmpty();
        assertThat(classifier.detect("metadata.cpf", "tok_cpf_" + "A".repeat(32))).isEmpty();
    }

    @Test
    void eventClassificationIsTheHighestLevelAmongSensitiveFieldsWithInternalFloor() {
        assertThat(classifier.classify(Map.of("metadata.hourOfDay", "03")).classification())
                .isEqualTo(DataClassification.INTERNAL);
        assertThat(classifier.classify(Map.of("metadata.clientIp", "203.0.113.1")).classification())
                .isEqualTo(DataClassification.INTERNAL);

        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("metadata.email", "ana@example.com");
        assertThat(classifier.classify(fields).classification()).isEqualTo(DataClassification.SENSITIVE);

        fields.put("metadata.customerCpf", "529.982.247-25");
        fields.put("metadata.httpStatus", "403");
        ClassificationResult result = classifier.classify(fields);

        assertThat(result.classification()).isEqualTo(DataClassification.RESTRICTED);
        assertThat(result.sensitiveFields()).extracting(SensitiveField::path)
                .containsExactly("metadata.email", "metadata.customerCpf");
    }

    @Test
    void classificationIsDeterministic() {
        Map<String, String> fields = Map.of("metadata.email", "ana@example.com", "metadata.cpf", "52998224725");

        assertThat(classifier.classify(fields)).isEqualTo(classifier.classify(fields));
    }
}
