package com.coopshield.soc.alert.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * Entrada imutavel do historico de um alerta: quem mudou o estado, quando,
 * de onde para onde e por que ({@code reason} pode ser nulo quando a
 * transicao nao exige justificativa).
 */
public record AlertTransition(AlertStatus fromStatus, AlertStatus toStatus, String actor, Instant at, String reason) {

    public AlertTransition {
        Objects.requireNonNull(fromStatus, "fromStatus must not be null");
        Objects.requireNonNull(toStatus, "toStatus must not be null");
        Objects.requireNonNull(actor, "actor must not be null");
        Objects.requireNonNull(at, "at must not be null");
    }
}
