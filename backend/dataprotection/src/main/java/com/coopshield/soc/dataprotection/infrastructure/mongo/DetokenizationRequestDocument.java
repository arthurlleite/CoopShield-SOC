package com.coopshield.soc.dataprotection.infrastructure.mongo;

import com.coopshield.soc.dataprotection.application.DetokenizationRecord;
import com.coopshield.soc.dataprotection.domain.DetokenizationDenialReason;
import com.coopshield.soc.dataprotection.domain.DetokenizationOutcome;
import com.coopshield.soc.dataprotection.domain.SensitiveDataType;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.UUID;

/**
 * Modelo de persistencia da colecao {@code detokenization_requests}. Sem
 * TTL: como {@code audit_logs}, o historico de destokenizacao nao expira
 * automaticamente. Nunca contem o valor destokenizado.
 */
@Document(collection = "detokenization_requests")
public class DetokenizationRequestDocument {

    @Id
    private String requestId;

    @Indexed
    private String actor;

    private String actorRole;
    private String token;
    private SensitiveDataType tokenType;
    private String justification;
    private String correlationId;
    private DetokenizationOutcome outcome;
    private DetokenizationDenialReason reason;

    @Indexed
    private Instant requestedAt;

    protected DetokenizationRequestDocument() {
        // Construtor exigido pelo Spring Data para materializacao via reflexao.
    }

    static DetokenizationRequestDocument fromDomain(DetokenizationRecord record) {
        DetokenizationRequestDocument document = new DetokenizationRequestDocument();
        document.requestId = record.requestId().toString();
        document.actor = record.actor();
        document.actorRole = record.actorRole();
        document.token = record.token();
        document.tokenType = record.tokenType();
        document.justification = record.justification();
        document.correlationId = record.correlationId();
        document.outcome = record.outcome();
        document.reason = record.reason();
        document.requestedAt = record.requestedAt();
        return document;
    }

    DetokenizationRecord toDomain() {
        return new DetokenizationRecord(UUID.fromString(requestId), actor, actorRole, token, tokenType, justification,
                correlationId, outcome, reason, requestedAt);
    }
}
