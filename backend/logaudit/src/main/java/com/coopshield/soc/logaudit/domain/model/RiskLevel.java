package com.coopshield.soc.logaudit.domain.model;

/**
 * Nivel de risco derivado da matriz probabilidade x impacto (5x5), no
 * estilo da ISO/IEC 27005. A severidade de um achado nunca e definida
 * diretamente: ela sempre resulta desta matriz, para que exista uma unica
 * regra de classificacao documentada.
 */
public enum RiskLevel {
    LOW("Baixo"),
    MEDIUM("Médio"),
    HIGH("Alto"),
    CRITICAL("Crítico");

    private final String label;

    RiskLevel(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** Classifica a pontuacao probabilidade x impacto (1 a 25). */
    public static RiskLevel fromMatrixScore(int score) {
        if (score >= 20) {
            return CRITICAL;
        }
        if (score >= 12) {
            return HIGH;
        }
        if (score >= 6) {
            return MEDIUM;
        }
        return LOW;
    }

    /** Classifica a pontuacao global do relatorio (0 a 100). */
    public static RiskLevel fromOverallScore(int score) {
        if (score >= 80) {
            return CRITICAL;
        }
        if (score >= 60) {
            return HIGH;
        }
        if (score >= 30) {
            return MEDIUM;
        }
        return LOW;
    }
}
