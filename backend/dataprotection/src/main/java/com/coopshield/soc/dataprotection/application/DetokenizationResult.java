package com.coopshield.soc.dataprotection.application;

import com.coopshield.soc.dataprotection.domain.DetokenizationDenialReason;
import com.coopshield.soc.dataprotection.domain.DetokenizationOutcome;
import com.coopshield.soc.dataprotection.domain.SensitiveDataType;

import java.time.Instant;
import java.util.UUID;

/**
 * Resultado de uma solicitacao de destokenizacao. {@code value} so e
 * preenchido quando {@code outcome} e {@link DetokenizationOutcome#GRANTED};
 * {@link #toString()} nunca o inclui, para que um log descuidado do
 * resultado nao exponha o dado.
 */
public record DetokenizationResult(UUID requestId, DetokenizationOutcome outcome, DetokenizationDenialReason reason,
                                   String token, SensitiveDataType type, String value, String maskedValue,
                                   Instant requestedAt) {

    public boolean granted() {
        return outcome == DetokenizationOutcome.GRANTED;
    }

    @Override
    public String toString() {
        return "DetokenizationResult[requestId=" + requestId + ", outcome=" + outcome + ", reason=" + reason
                + ", type=" + type + "]";
    }
}
