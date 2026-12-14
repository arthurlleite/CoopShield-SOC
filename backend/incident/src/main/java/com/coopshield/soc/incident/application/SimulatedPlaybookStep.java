package com.coopshield.soc.incident.application;

/** Resultado da execucao simulada de um passo, conforme devolvido pelo catalogo de playbooks. */
public record SimulatedPlaybookStep(String playbookId, String playbookName, String stepId, String stepTitle,
                                    String phase, String actionType, boolean automated, String outcome) {
}
