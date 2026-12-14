package com.coopshield.soc.incident.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Registro da execucao SIMULADA de um passo de playbook no incidente.
 * {@code simulated} e sempre {@code true}: nenhuma acao real e executada.
 */
public record PlaybookExecution(
        UUID executionId,
        String playbookId,
        String stepId,
        String stepTitle,
        String phase,
        String actionType,
        boolean automated,
        boolean simulated,
        String outcome,
        String executedBy,
        Instant executedAt
) {

    public PlaybookExecution {
        Objects.requireNonNull(executionId, "executionId must not be null");
        Objects.requireNonNull(playbookId, "playbookId must not be null");
        Objects.requireNonNull(stepId, "stepId must not be null");
        Objects.requireNonNull(stepTitle, "stepTitle must not be null");
        Objects.requireNonNull(phase, "phase must not be null");
        Objects.requireNonNull(actionType, "actionType must not be null");
        Objects.requireNonNull(outcome, "outcome must not be null");
        Objects.requireNonNull(executedBy, "executedBy must not be null");
        Objects.requireNonNull(executedAt, "executedAt must not be null");
        if (!simulated) {
            throw new IllegalArgumentException("playbook executions are always simulated");
        }
    }
}
