package com.coopshield.soc.dataprotection.infrastructure.web;

import com.coopshield.soc.dataprotection.application.DetokenizationResult;

import java.time.Instant;

/** Resposta de uma destokenizacao concedida. Servida sempre com {@code Cache-Control: no-store}. */
public record DetokenizeResponse(String requestId, String token, String type, String value, String maskedValue,
                                 Instant grantedAt) {

    static DetokenizeResponse from(DetokenizationResult result) {
        return new DetokenizeResponse(result.requestId().toString(), result.token(), result.type().name(),
                result.value(), result.maskedValue(), result.requestedAt());
    }

    @Override
    public String toString() {
        return "DetokenizeResponse[requestId=" + requestId + ", type=" + type + "]";
    }
}
