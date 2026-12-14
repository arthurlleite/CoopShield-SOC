package com.coopshield.soc.dataprotection.infrastructure.mongo;

import com.coopshield.soc.dataprotection.application.EncryptedValue;
import com.coopshield.soc.dataprotection.application.VaultEntry;
import com.coopshield.soc.dataprotection.domain.SensitiveDataType;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Modelo de persistencia da colecao {@code token_vault}: o token como
 * {@code _id} (unicidade nativa, gravacao idempotente) e o valor original
 * apenas cifrado (AES-256-GCM), com IV e identificador de chave.
 */
@Document(collection = "token_vault")
public class TokenVaultDocument {

    @Id
    private String token;

    private SensitiveDataType type;

    @Indexed
    private String keyId;

    private String iv;
    private String ciphertext;
    private Instant createdAt;

    protected TokenVaultDocument() {
        // Construtor exigido pelo Spring Data para materializacao via reflexao.
    }

    TokenVaultDocument(String token, SensitiveDataType type, String keyId, String iv, String ciphertext, Instant createdAt) {
        this.token = token;
        this.type = type;
        this.keyId = keyId;
        this.iv = iv;
        this.ciphertext = ciphertext;
        this.createdAt = createdAt;
    }

    static TokenVaultDocument fromDomain(VaultEntry entry) {
        return new TokenVaultDocument(entry.token(), entry.type(), entry.value().keyId(), entry.value().iv(),
                entry.value().ciphertext(), entry.createdAt());
    }

    VaultEntry toDomain() {
        return new VaultEntry(token, type, new EncryptedValue(keyId, iv, ciphertext), createdAt);
    }
}
