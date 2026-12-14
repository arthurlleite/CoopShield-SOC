package com.coopshield.soc.dataprotection.infrastructure.crypto;

import com.coopshield.soc.dataprotection.TestKeys;
import com.coopshield.soc.dataprotection.application.EncryptedValue;
import com.coopshield.soc.dataprotection.application.VaultIntegrityException;
import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AesGcmValueCipherTest {

    private static final String AAD = "tok_cpf_AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA";

    private final AesGcmValueCipher cipher = TestKeys.cipher();

    @Test
    void roundTripsThePlaintextAndNeverStoresItInClear() {
        EncryptedValue encrypted = cipher.encrypt("529.982.247-25", AAD);

        assertThat(encrypted.keyId()).isEqualTo("test-v1");
        assertThat(Base64.getDecoder().decode(encrypted.iv())).hasSize(12);
        assertThat(encrypted.ciphertext()).doesNotContain("529");
        assertThat(new String(Base64.getDecoder().decode(encrypted.ciphertext()))).doesNotContain("529.982.247-25");
        assertThat(encrypted.toString()).doesNotContain(encrypted.ciphertext());
        assertThat(cipher.decrypt(encrypted, AAD)).isEqualTo("529.982.247-25");
    }

    @Test
    void everyEncryptionUsesAFreshRandomIv() {
        Set<String> ivs = new HashSet<>();
        Set<String> ciphertexts = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            EncryptedValue encrypted = cipher.encrypt("same value", AAD);
            ivs.add(encrypted.iv());
            ciphertexts.add(encrypted.ciphertext());
        }

        assertThat(ivs).hasSize(200);
        assertThat(ciphertexts).hasSize(200);
    }

    @Test
    void detectsTamperedCiphertext() {
        EncryptedValue encrypted = cipher.encrypt("ana@example.com", AAD);
        byte[] bytes = Base64.getDecoder().decode(encrypted.ciphertext());
        bytes[0] ^= 0x01;
        EncryptedValue tampered = new EncryptedValue(encrypted.keyId(), encrypted.iv(), Base64.getEncoder().encodeToString(bytes));

        assertThatThrownBy(() -> cipher.decrypt(tampered, AAD))
                .isInstanceOf(VaultIntegrityException.class)
                .hasMessageNotContaining("ana@example.com");
    }

    @Test
    void detectsTamperedIvAndCiphertextMovedToAnotherToken() {
        EncryptedValue encrypted = cipher.encrypt("ana@example.com", AAD);
        byte[] iv = Base64.getDecoder().decode(encrypted.iv());
        iv[0] ^= 0x01;

        assertThatThrownBy(() -> cipher.decrypt(new EncryptedValue("test-v1", Base64.getEncoder().encodeToString(iv),
                encrypted.ciphertext()), AAD)).isInstanceOf(VaultIntegrityException.class);
        assertThatThrownBy(() -> cipher.decrypt(encrypted, "tok_cpf_BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB"))
                .isInstanceOf(VaultIntegrityException.class);
    }

    @Test
    void failsIntegrityWithUnknownKeyIdOrWrongKey() {
        EncryptedValue encrypted = cipher.encrypt("x", AAD);
        AesGcmValueCipher otherKey = new AesGcmValueCipher("test-v1", Map.of("test-v1", TestKeys.key(10)), new SecureRandom());

        assertThatThrownBy(() -> cipher.decrypt(new EncryptedValue("unknown", encrypted.iv(), encrypted.ciphertext()), AAD))
                .isInstanceOf(VaultIntegrityException.class);
        assertThatThrownBy(() -> otherKey.decrypt(encrypted, AAD)).isInstanceOf(VaultIntegrityException.class);
    }

    @Test
    void decryptsValuesWrittenWithAPreviousKeyAfterRotation() {
        EncryptedValue old = cipher.encrypt("valor antigo", AAD);
        AesGcmValueCipher rotated = new AesGcmValueCipher("test-v2",
                Map.of("test-v2", TestKeys.key(11), "test-v1", TestKeys.key(9)), new SecureRandom());

        assertThat(rotated.decrypt(old, AAD)).isEqualTo("valor antigo");
        assertThat(rotated.encrypt("novo", AAD).keyId()).isEqualTo("test-v2");
    }

    @Test
    void rejectsKeysThatAreNotAes256() {
        assertThatThrownBy(() -> new AesGcmValueCipher("k", Map.of("k", new byte[16]), new SecureRandom()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AesGcmValueCipher("missing", Map.of("k", TestKeys.key(1)), new SecureRandom()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
