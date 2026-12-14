package com.coopshield.soc.alert.domain;

/**
 * Prioridade de atendimento derivada deterministicamente da pontuacao de
 * risco final (0-100) calculada pelo modulo {@code risk}. Faixas fixas,
 * documentadas em docs/adr/ADR-017-alertas-incidentes-playbooks.md:
 * <ul>
 *   <li>P1: 80-100 (atendimento imediato)</li>
 *   <li>P2: 60-79</li>
 *   <li>P3: 40-59</li>
 *   <li>P4: 0-39</li>
 * </ul>
 */
public enum AlertPriority {
    P1,
    P2,
    P3,
    P4;

    public static AlertPriority fromScore(int score) {
        if (score < 0 || score > 100) {
            throw new IllegalArgumentException("score must be between 0 and 100");
        }
        if (score >= 80) {
            return P1;
        }
        if (score >= 60) {
            return P2;
        }
        if (score >= 40) {
            return P3;
        }
        return P4;
    }
}
