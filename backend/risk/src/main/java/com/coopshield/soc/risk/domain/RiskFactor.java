package com.coopshield.soc.risk.domain;

import java.util.Objects;

/**
 * Uma contribuicao individual, explicita e nomeada, para a pontuacao final de
 * um {@link RiskAssessment} — ver docs/adr/ADR-015-motor-de-risco.md. Nunca
 * agregado silenciosamente: cada fator aparece na resposta da API tal como
 * calculado, com sua propria explicacao textual.
 */
public record RiskFactor(String name, int points, String detail) {

    public RiskFactor {
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(detail, "detail must not be null");
        if (name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        if (points < 0) {
            throw new IllegalArgumentException("points must not be negative");
        }
    }
}
