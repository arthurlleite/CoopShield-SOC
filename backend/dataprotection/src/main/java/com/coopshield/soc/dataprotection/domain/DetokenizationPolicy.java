package com.coopshield.soc.dataprotection.domain;

import com.coopshield.soc.sharedkernel.identity.Role;

import java.time.Duration;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * Regras de negocio da destokenizacao (RF-07): quem pode pedir, o que conta
 * como justificativa e quantas solicitacoes um ator pode fazer por janela.
 * Perfis autorizados seguem docs/architecture/roles-permissions.md
 * ("Solicitar destokenizacao": SOC_ANALYST, SOC_MANAGER e AUDITOR, sempre
 * com justificativa).
 *
 * @param minJustificationLength tamanho minimo (apos trim) da justificativa
 * @param maxJustificationLength tamanho maximo da justificativa
 * @param maxRequestsPerWindow   limite de solicitacoes por ator na janela
 * @param window                 janela deslizante do limite
 */
public record DetokenizationPolicy(int minJustificationLength, int maxJustificationLength,
                                   int maxRequestsPerWindow, Duration window) {

    public static final Set<Role> ALLOWED_ROLES = EnumSet.of(Role.SOC_ANALYST, Role.SOC_MANAGER, Role.AUDITOR);

    public DetokenizationPolicy {
        if (minJustificationLength < 1 || maxJustificationLength < minJustificationLength) {
            throw new IllegalArgumentException("invalid justification length bounds");
        }
        if (maxRequestsPerWindow < 1) {
            throw new IllegalArgumentException("maxRequestsPerWindow must be positive");
        }
        if (window == null || window.isNegative() || window.isZero()) {
            throw new IllegalArgumentException("window must be positive");
        }
    }

    public static DetokenizationPolicy defaults() {
        return new DetokenizationPolicy(20, 500, 30, Duration.ofHours(1));
    }

    public boolean allows(Role role) {
        return role != null && ALLOWED_ROLES.contains(role);
    }

    /** Vazio se a justificativa e aceitavel; senao, o motivo da recusa. */
    public Optional<DetokenizationDenialReason> checkJustification(String justification) {
        if (justification == null) {
            return Optional.of(DetokenizationDenialReason.INVALID_JUSTIFICATION);
        }
        int length = justification.strip().length();
        if (length < minJustificationLength || length > maxJustificationLength) {
            return Optional.of(DetokenizationDenialReason.INVALID_JUSTIFICATION);
        }
        return Optional.empty();
    }

    public boolean exceedsRateLimit(long attemptsInWindow) {
        return attemptsInWindow >= maxRequestsPerWindow;
    }
}
