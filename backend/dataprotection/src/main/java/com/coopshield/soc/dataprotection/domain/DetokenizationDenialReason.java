package com.coopshield.soc.dataprotection.domain;

/**
 * Motivo pelo qual uma solicitacao de destokenizacao foi negada. Todo motivo
 * gera registro de auditoria {@code DETOKENIZATION_DENIED}.
 */
public enum DetokenizationDenialReason {
    /** Perfil do solicitante nao esta entre os autorizados (docs/architecture/roles-permissions.md). */
    ROLE_NOT_ALLOWED,
    /** Justificativa ausente, curta demais ou longa demais. */
    INVALID_JUSTIFICATION,
    /** O valor enviado nao tem o formato de um token emitido por dataprotection. */
    INVALID_TOKEN,
    /** correlationId informado nao e um UUID. */
    INVALID_CORRELATION_ID,
    /** Limite de solicitacoes por ator na janela de uma hora atingido. */
    RATE_LIMITED,
    /** Token bem formado, mas inexistente no cofre. */
    TOKEN_NOT_FOUND,
    /** O valor cifrado no cofre falhou a verificacao de integridade do AES-GCM (adulteracao ou chave errada). */
    INTEGRITY_FAILURE
}
