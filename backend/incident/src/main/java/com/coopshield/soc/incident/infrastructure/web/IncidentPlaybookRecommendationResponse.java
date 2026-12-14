package com.coopshield.soc.incident.infrastructure.web;

import com.coopshield.soc.incident.application.RecommendedPlaybook;
import com.coopshield.soc.incident.domain.Incident;

import java.util.List;

/**
 * Playbook recomendado para um incidente, com o progresso de cada passo
 * neste incidente ({@code executed}).
 */
public record IncidentPlaybookRecommendationResponse(
        int rank, String playbookId, String name, String description, List<String> mitreTechniques,
        List<String> matchedRuleIds, int hintCount, String rationale, List<StepResponse> steps
) {

    public static IncidentPlaybookRecommendationResponse from(RecommendedPlaybook playbook, Incident incident) {
        return new IncidentPlaybookRecommendationResponse(playbook.rank(), playbook.playbookId(), playbook.name(),
                playbook.description(), playbook.mitreTechniques(), playbook.matchedRuleIds(), playbook.hintCount(),
                playbook.rationale(), playbook.steps().stream()
                .map(step -> new StepResponse(step.stepId(), step.order(), step.phase(), step.actionType(),
                        step.automated(), step.title(), step.description(),
                        incident.hasExecuted(playbook.playbookId(), step.stepId())))
                .toList());
    }

    public record StepResponse(String stepId, int order, String phase, String actionType, boolean automated,
                               String title, String description, boolean executed) {
    }
}
