package com.coopshield.soc.dataprotection.domain;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class LogSafeTest {

    @Test
    void redactsSensitiveValuesEmbeddedInFreeText() {
        String text = "Cliente 529.982.247-25 (ana@example.com, cartao 4111 1111 1111 1111, tel (11) 91234-5678) ligou";

        String redacted = LogSafe.redact(text);

        assertThat(redacted)
                .doesNotContain("529.982.247-25")
                .doesNotContain("ana@example.com")
                .doesNotContain("4111 1111 1111 1111")
                .doesNotContain("91234-5678")
                .contains("***.982.247-**")
                .contains("a***@e***.com")
                .contains("**** **** **** 1111")
                .startsWith("Cliente ")
                .endsWith(" ligou");
    }

    @Test
    void keepsOrdinaryTextAndTokensIntactAndStripsLineBreaks() {
        String token = "tok_cpf_" + "Ab_-".repeat(8);

        assertThat(LogSafe.redact("Investigacao do alerta 42 referente ao " + token + "\nok"))
                .isEqualTo("Investigacao do alerta 42 referente ao " + token + " ok");
        assertThat(LogSafe.redact(null)).isEmpty();
    }

    @Test
    void masksLongDigitSequencesEvenWithoutValidCheckDigits() {
        assertThat(LogSafe.redact("doc 12345678901 x")).doesNotContain("12345678901");
    }

    @Test
    void summarizesClassificationByPathAndTypeOnly() {
        ClassificationResult result = new SensitiveDataClassifier().classify(Map.of("metadata.cpf", "52998224725"));

        assertThat(LogSafe.summarize(result)).isEqualTo("RESTRICTED [metadata.cpf:CPF]").doesNotContain("52998224725");
    }
}
