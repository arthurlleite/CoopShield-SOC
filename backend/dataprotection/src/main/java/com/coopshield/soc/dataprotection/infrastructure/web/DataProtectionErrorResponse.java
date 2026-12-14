package com.coopshield.soc.dataprotection.infrastructure.web;

/**
 * Corpo de erro dos endpoints de dataprotection, no mesmo formato
 * {@code {error, message}} das respostas 401/403 do modulo accesscontrol,
 * mais o {@code requestId} da tentativa auditada quando houver. Mensagens
 * genericas: nunca ecoam token, justificativa ou valor.
 */
public record DataProtectionErrorResponse(String error, String message, String requestId) {
}
