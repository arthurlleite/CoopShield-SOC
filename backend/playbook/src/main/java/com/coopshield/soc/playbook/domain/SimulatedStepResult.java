package com.coopshield.soc.playbook.domain;

import java.util.Objects;

/**
 * Resultado da execucao SIMULADA de um passo de playbook. {@code simulated}
 * e sempre {@code true}: o CoopShield SOC nunca executa acoes reais de
 * resposta - o resultado existe para registrar, na linha do tempo do
 * incidente e na auditoria, o que teria sido feito.
 */
public record SimulatedStepResult(
        String playbookId,
        String playbookName,
        String stepId,
        String stepTitle,
        ResponsePhase phase,
        PlaybookActionType actionType,
        boolean automated,
        boolean simulated,
        String outcome
) {

    public SimulatedStepResult {
        Objects.requireNonNull(playbookId, "playbookId must not be null");
        Objects.requireNonNull(playbookName, "playbookName must not be null");
        Objects.requireNonNull(stepId, "stepId must not be null");
        Objects.requireNonNull(stepTitle, "stepTitle must not be null");
        Objects.requireNonNull(phase, "phase must not be null");
        Objects.requireNonNull(actionType, "actionType must not be null");
        Objects.requireNonNull(outcome, "outcome must not be null");
        if (!simulated) {
            throw new IllegalArgumentException("playbook steps are always simulated");
        }
    }

    public static SimulatedStepResult of(Playbook playbook, PlaybookStep step) {
        String outcome = step.automated()
                ? "[SIMULADO] " + step.actionType().simulatedEffect() + ". Nenhuma acao real foi executada em"
                        + " contas, sessoes, dispositivos ou sistemas."
                : "[CHECKLIST] Item manual registrado como concluido pelo analista: " + step.title() + ".";
        return new SimulatedStepResult(playbook.id(), playbook.name(), step.id(), step.title(), step.phase(),
                step.actionType(), step.automated(), true, outcome);
    }
}
