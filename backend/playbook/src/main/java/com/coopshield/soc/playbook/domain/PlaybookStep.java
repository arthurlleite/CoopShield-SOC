package com.coopshield.soc.playbook.domain;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Um passo ordenado de um {@link Playbook}: fase NIST SP 800-61, tipo de
 * acao (automatizada simulada ou checklist manual) e instrucao ao analista.
 */
public record PlaybookStep(
        String id,
        int order,
        ResponsePhase phase,
        PlaybookActionType actionType,
        String title,
        String description
) {

    private static final Pattern STEP_ID = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    public PlaybookStep {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(phase, "phase must not be null");
        Objects.requireNonNull(actionType, "actionType must not be null");
        Objects.requireNonNull(title, "title must not be null");
        Objects.requireNonNull(description, "description must not be null");
        if (!STEP_ID.matcher(id).matches()) {
            throw new IllegalArgumentException("step id must be lowercase kebab-case: " + id);
        }
        if (order < 1) {
            throw new IllegalArgumentException("step order must be positive: " + id);
        }
        if (title.isBlank()) {
            throw new IllegalArgumentException("step title must not be blank: " + id);
        }
        if (description.isBlank()) {
            throw new IllegalArgumentException("step description must not be blank: " + id);
        }
    }

    public boolean automated() {
        return actionType.automated();
    }
}
