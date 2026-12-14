package com.coopshield.soc.dataprotection.application;

import java.util.Objects;

/**
 * Valor cifrado (AES-256-GCM) como guardado no cofre de tokens.
 *
 * @param keyId      identificador da chave usada, para permitir rotacao
 * @param iv         vetor de inicializacao de 96 bits, aleatorio por registro (base64)
 * @param ciphertext texto cifrado com a tag de autenticacao anexada (base64)
 */
public record EncryptedValue(String keyId, String iv, String ciphertext) {

    public EncryptedValue {
        Objects.requireNonNull(keyId, "keyId must not be null");
        Objects.requireNonNull(iv, "iv must not be null");
        Objects.requireNonNull(ciphertext, "ciphertext must not be null");
    }

    @Override
    public String toString() {
        return "EncryptedValue[keyId=" + keyId + "]";
    }
}
