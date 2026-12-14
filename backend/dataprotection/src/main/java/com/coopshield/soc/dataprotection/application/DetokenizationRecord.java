package com.coopshield.soc.dataprotection.application;

import com.coopshield.soc.dataprotection.domain.DetokenizationDenialReason;
import com.coopshield.soc.dataprotection.domain.DetokenizationOutcome;
import com.coopshield.soc.dataprotection.domain.SensitiveDataType;

import java.time.Instant;
import java.util.UUID;

/**
 * Registro de uma tentativa de destokenizacao (concedida ou negada) mantido
 * pelo proprio modulo para revisao pelo auditor e para o limite por ator.
 * Contem apenas o token (ou sua forma redigida, se malformado) e a
 * justificativa redigida - nunca o valor destokenizado.
 */
public record DetokenizationRecord(UUID requestId, String actor, String actorRole, String token,
                                   SensitiveDataType tokenType, String justification, String correlationId,
                                   DetokenizationOutcome outcome, DetokenizationDenialReason reason,
                                   Instant requestedAt) {
}
