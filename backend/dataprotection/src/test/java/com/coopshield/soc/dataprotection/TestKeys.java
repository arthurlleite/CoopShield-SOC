package com.coopshield.soc.dataprotection;

import com.coopshield.soc.dataprotection.infrastructure.crypto.AesGcmValueCipher;
import com.coopshield.soc.dataprotection.infrastructure.crypto.HmacSha256TokenGenerator;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Map;

/** Chaves fixas e sinteticas para testes unitarios. */
public final class TestKeys {

    private TestKeys() {
    }

    public static byte[] key(int fill) {
        byte[] key = new byte[32];
        Arrays.fill(key, (byte) fill);
        return key;
    }

    public static HmacSha256TokenGenerator tokenGenerator() {
        return new HmacSha256TokenGenerator(key(7));
    }

    public static AesGcmValueCipher cipher() {
        return new AesGcmValueCipher("test-v1", Map.of("test-v1", key(9)), new SecureRandom());
    }
}
