package com.coopshield.soc.dataprotection.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DataMaskerTest {

    @Test
    void masksEachTypeKeepingOnlyTheMinimumForRecognition() {
        assertThat(DataMasker.mask(SensitiveDataType.CPF, "123.456.789-09")).isEqualTo("***.456.789-**");
        assertThat(DataMasker.mask(SensitiveDataType.CPF, "12345678909")).isEqualTo("***.456.789-**");
        assertThat(DataMasker.mask(SensitiveDataType.CNPJ, "11.222.333/0001-81")).isEqualTo("**.***.333/0001-**");
        assertThat(DataMasker.mask(SensitiveDataType.EMAIL, "ana.souza@dominio.com")).isEqualTo("a***@d***.com");
        assertThat(DataMasker.mask(SensitiveDataType.PHONE, "(11) 91234-5678")).isEqualTo("(**) *****-5678");
        assertThat(DataMasker.mask(SensitiveDataType.PAYMENT_CARD, "4111 1111 1111 1234")).isEqualTo("**** **** **** 1234");
        assertThat(DataMasker.mask(SensitiveDataType.BANK_ACCOUNT, "12345-6")).isEqualTo("****56");
        assertThat(DataMasker.mask(SensitiveDataType.BANK_BRANCH, "0001")).isEqualTo("***1");
        assertThat(DataMasker.mask(SensitiveDataType.PERSON_NAME, "Maria da Silva")).isEqualTo("M*** d*** S***");
        assertThat(DataMasker.mask(SensitiveDataType.IP_ADDRESS, "203.0.113.10")).isEqualTo("203.***.***.***");
        assertThat(DataMasker.mask(SensitiveDataType.PIX_KEY, "ana@example.com")).isEqualTo("a***@e***.com");
        assertThat(DataMasker.mask(SensitiveDataType.PIX_KEY, "529.982.247-25")).isEqualTo("***.982.247-**");
    }

    @Test
    void fallsBackToGenericMaskWhenValueDoesNotMatchTheExpectedFormat() {
        assertThat(DataMasker.mask(SensitiveDataType.CPF, "123")).isEqualTo("****");
        assertThat(DataMasker.mask(SensitiveDataType.EMAIL, "not-an-email-value")).isEqualTo("************ue");
        assertThat(DataMasker.mask(SensitiveDataType.CPF, null)).isEqualTo("****");
    }

    @Test
    void maskedValueNeverContainsTheFullOriginal() {
        String cpf = "529.982.247-25";
        assertThat(DataMasker.mask(SensitiveDataType.CPF, cpf)).doesNotContain("529").doesNotContain("25");
        assertThat(DataMasker.mask(SensitiveDataType.PAYMENT_CARD, "4111111111111111")).doesNotContain("411111");
    }
}
