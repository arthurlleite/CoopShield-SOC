package com.coopshield.soc.dataprotection.infrastructure.crypto;

import com.coopshield.soc.dataprotection.TestKeys;
import com.coopshield.soc.dataprotection.domain.SensitiveDataType;
import com.coopshield.soc.dataprotection.domain.TokenFormat;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HmacSha256TokenGeneratorTest {

    private final HmacSha256TokenGenerator generator = TestKeys.tokenGenerator();

    @Test
    void sameValueAndTypeAlwaysProduceTheSameWellFormedToken() {
        String first = generator.tokenFor(SensitiveDataType.CPF, "52998224725");
        String second = generator.tokenFor(SensitiveDataType.CPF, "52998224725");

        assertThat(first).isEqualTo(second).startsWith("tok_cpf_").doesNotContain("52998224725");
        assertThat(TokenFormat.typeOf(first)).contains(SensitiveDataType.CPF);
    }

    @Test
    void differentValuesProduceDifferentTokens() {
        assertThat(generator.tokenFor(SensitiveDataType.CPF, "52998224725"))
                .isNotEqualTo(generator.tokenFor(SensitiveDataType.CPF, "11144477735"));
    }

    @Test
    void typeIsPartOfTheDerivationSoTheSameValueInAnotherTypeGetsAnUnrelatedToken() {
        String asCpf = generator.tokenFor(SensitiveDataType.CPF, "52998224725");
        String asPhone = generator.tokenFor(SensitiveDataType.PHONE, "52998224725");

        assertThat(asCpf.substring("tok_cpf_".length())).isNotEqualTo(asPhone.substring("tok_phone_".length()));
    }

    @Test
    void differentKeysProduceDifferentTokens() {
        HmacSha256TokenGenerator otherKey = new HmacSha256TokenGenerator(TestKeys.key(8));

        assertThat(otherKey.tokenFor(SensitiveDataType.EMAIL, "ana@example.com"))
                .isNotEqualTo(generator.tokenFor(SensitiveDataType.EMAIL, "ana@example.com"));
    }

    @Test
    void rejectsKeysShorterThan256Bits() {
        assertThatThrownBy(() -> new HmacSha256TokenGenerator(new byte[16])).isInstanceOf(IllegalArgumentException.class);
    }
}
