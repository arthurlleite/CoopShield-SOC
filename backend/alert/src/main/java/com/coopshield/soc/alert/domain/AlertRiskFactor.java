package com.coopshield.soc.alert.domain;

import java.util.Objects;

/** Fator de risco explicito recebido do modulo {@code risk} (RF-11, RNF-03). */
public record AlertRiskFactor(String name, int points, String detail) {

    public AlertRiskFactor {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(detail, "detail must not be null");
    }
}
