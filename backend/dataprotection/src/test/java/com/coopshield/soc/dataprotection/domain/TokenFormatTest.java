package com.coopshield.soc.dataprotection.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TokenFormatTest {

    @Test
    void buildsAndParsesTokensWithTypePrefix() {
        String token = TokenFormat.build(SensitiveDataType.EMAIL, "x".repeat(32));

        assertThat(token).isEqualTo("tok_email_" + "x".repeat(32));
        assertThat(TokenFormat.typeOf(token)).contains(SensitiveDataType.EMAIL);
    }

    @Test
    void rejectsMalformedTokensAndUnknownTypeCodes() {
        assertThat(TokenFormat.isToken("tok_cpf_short")).isFalse();
        assertThat(TokenFormat.isToken("tok_zzz_" + "a".repeat(32))).isFalse();
        assertThat(TokenFormat.isToken("529.982.247-25")).isFalse();
        assertThat(TokenFormat.isToken(null)).isFalse();
        assertThatThrownBy(() -> TokenFormat.build(SensitiveDataType.CPF, "abc")).isInstanceOf(IllegalArgumentException.class);
    }
}
