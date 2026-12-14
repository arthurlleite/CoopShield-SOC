package com.coopshield.soc.dataprotection.application;

import com.coopshield.soc.dataprotection.domain.SensitiveDataType;

import java.time.Instant;
import java.util.Objects;

/**
 * Registro do cofre de tokens: o token (chave), o tipo do dado e o valor
 * original cifrado. O valor em claro nunca e persistido.
 */
public record VaultEntry(String token, SensitiveDataType type, EncryptedValue value, Instant createdAt) {

    public VaultEntry {
        Objects.requireNonNull(token, "token must not be null");
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(value, "value must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
    }
}
