package com.coopshield.soc.dataprotection.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentValidatorsTest {

    @ParameterizedTest
    @ValueSource(strings = {"529.982.247-25", "52998224725", "111.444.777-35"})
    void acceptsCpfWithValidCheckDigits(String cpf) {
        assertThat(DocumentValidators.isValidCpf(cpf)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"529.982.247-26", "111.111.111-11", "1234567890", "", "abc.def.ghi-jk"})
    void rejectsCpfWithWrongCheckDigitsRepeatedDigitsOrWrongLength(String cpf) {
        assertThat(DocumentValidators.isValidCpf(cpf)).isFalse();
    }

    @Test
    void rejectsNullCpf() {
        assertThat(DocumentValidators.isValidCpf(null)).isFalse();
    }

    @Test
    void validatesCnpjCheckDigits() {
        assertThat(DocumentValidators.isValidCnpj("11.222.333/0001-81")).isTrue();
        assertThat(DocumentValidators.isValidCnpj("11222333000181")).isTrue();
        assertThat(DocumentValidators.isValidCnpj("11.222.333/0001-82")).isFalse();
        assertThat(DocumentValidators.isValidCnpj("00.000.000/0000-00")).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"4111 1111 1111 1111", "5555555555554444", "4012-8888-8888-1881"})
    void acceptsCardNumbersThatPassLuhn(String card) {
        assertThat(DocumentValidators.passesLuhn(card)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"4111 1111 1111 1112", "123456789012", "00000000000000", "12345678901234567890"})
    void rejectsNumbersThatFailLuhnOrHaveInvalidLength(String card) {
        assertThat(DocumentValidators.passesLuhn(card)).isFalse();
    }
}
