package com.coopshield.soc.alert.infrastructure.web;

import com.coopshield.soc.alert.domain.AlertStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code reason} e obrigatoria ao encerrar (RESOLVED/FALSE_POSITIVE) ou reabrir. */
public record AlertTransitionRequest(
        @NotNull AlertStatus targetStatus,
        @Size(max = 1000) String reason
) {
}
