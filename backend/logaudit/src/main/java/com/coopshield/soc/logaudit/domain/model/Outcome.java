package com.coopshield.soc.logaudit.domain.model;

/**
 * Resultado de uma acao registrada em log ({@code event.outcome} no ECS).
 */
public enum Outcome {
    SUCCESS,
    FAILURE,
    UNKNOWN
}
