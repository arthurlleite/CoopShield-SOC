package com.coopshield.soc.alert.domain;

/**
 * Severidade herdada da regra de deteccao acionada. A ordem das constantes
 * e significativa (LOW &lt; MEDIUM &lt; HIGH &lt; CRITICAL) e usada para
 * comparar severidades.
 */
public enum AlertSeverity {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL
}
