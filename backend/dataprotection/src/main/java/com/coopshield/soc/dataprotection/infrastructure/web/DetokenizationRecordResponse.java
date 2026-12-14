package com.coopshield.soc.dataprotection.infrastructure.web;

import com.coopshield.soc.dataprotection.application.DetokenizationRecord;

import java.time.Instant;

/** Item do historico de destokenizacao exibido ao auditor (nunca contem o valor destokenizado). */
public record DetokenizationRecordResponse(String requestId, String actor, String actorRole, String token,
                                           String tokenType, String justification, String correlationId,
                                           String outcome, String reason, Instant requestedAt) {

    static DetokenizationRecordResponse from(DetokenizationRecord record) {
        return new DetokenizationRecordResponse(record.requestId().toString(), record.actor(), record.actorRole(),
                record.token(), record.tokenType() == null ? null : record.tokenType().name(), record.justification(),
                record.correlationId(), record.outcome().name(), record.reason() == null ? null : record.reason().name(),
                record.requestedAt());
    }
}
