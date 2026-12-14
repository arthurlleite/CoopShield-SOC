package com.coopshield.soc.dataprotection.infrastructure.mongo;

import com.coopshield.soc.dataprotection.application.TokenVault;
import com.coopshield.soc.dataprotection.application.VaultEntry;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.util.Optional;

/**
 * Adaptador MongoDB de {@link TokenVault}. Usa {@code insert} (nunca
 * upsert): dois eventos simultaneos com o mesmo valor geram o mesmo token,
 * e o segundo insert falha com chave duplicada - tratado como "ja existe",
 * mesmo padrao de idempotencia de {@code security_events}
 * (docs/adr/ADR-013-pipeline-ingestao-normalizacao.md).
 */
public class MongoTokenVault implements TokenVault {

    private final MongoTemplate mongoTemplate;

    public MongoTokenVault(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public boolean contains(String token) {
        return mongoTemplate.exists(Query.query(Criteria.where("_id").is(token)), TokenVaultDocument.class);
    }

    @Override
    public void storeIfAbsent(VaultEntry entry) {
        try {
            mongoTemplate.insert(TokenVaultDocument.fromDomain(entry));
        } catch (DuplicateKeyException e) {
            // Outro evento gravou o mesmo token primeiro; o registro existente prevalece.
        }
    }

    @Override
    public Optional<VaultEntry> find(String token) {
        return Optional.ofNullable(mongoTemplate.findById(token, TokenVaultDocument.class))
                .map(TokenVaultDocument::toDomain);
    }
}
