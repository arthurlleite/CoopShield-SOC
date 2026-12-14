package com.coopshield.soc.dataprotection.infrastructure.crypto;

import com.coopshield.soc.dataprotection.application.TokenGenerator;
import com.coopshield.soc.dataprotection.domain.SensitiveDataType;
import com.coopshield.soc.dataprotection.domain.TokenFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.Base64;
import java.util.Objects;

/**
 * Token deterministico = {@code tok_<tipo>_} + base64url dos primeiros 24
 * bytes de HMAC-SHA256(chave, tipo + "|" + valor canonico). Usa apenas
 * {@link Mac} da biblioteca padrao (nenhum algoritmo proprio). Sem a chave,
 * o token e indistinguivel de um valor aleatorio e nao permite recuperar o
 * valor por forca bruta - diferente de um hash sem chave (ver
 * docs/adr/ADR-018-protecao-de-dados-implementacao.md).
 */
public class HmacSha256TokenGenerator implements TokenGenerator {

    private static final String ALGORITHM = "HmacSHA256";
    private static final int TRUNCATED_BYTES = 24;

    private final SecretKeySpec key;

    public HmacSha256TokenGenerator(byte[] keyBytes) {
        Objects.requireNonNull(keyBytes, "keyBytes must not be null");
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException("token key must have at least 256 bits");
        }
        this.key = new SecretKeySpec(keyBytes.clone(), ALGORITHM);
    }

    @Override
    public String tokenFor(SensitiveDataType type, String canonicalValue) {
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(canonicalValue, "canonicalValue must not be null");
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            byte[] digest = mac.doFinal((type.name() + "|" + canonicalValue).getBytes(StandardCharsets.UTF_8));
            String body = Base64.getUrlEncoder().withoutPadding().encodeToString(Arrays.copyOf(digest, TRUNCATED_BYTES));
            return TokenFormat.build(type, body);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 not available", e);
        }
    }
}
