package com.coopshield.soc.incident.application;

import java.util.List;
import java.util.Objects;

/** Playbook recomendado para um incidente, na ordem de {@code rank} (1 = melhor). */
public record RecommendedPlaybook(
        int rank,
        String playbookId,
        String name,
        String description,
        List<String> mitreTechniques,
        List<String> matchedRuleIds,
        int hintCount,
        String rationale,
        List<Step> steps
) {

    public RecommendedPlaybook {
        Objects.requireNonNull(playbookId, "playbookId must not be null");
        mitreTechniques = List.copyOf(mitreTechniques);
        matchedRuleIds = List.copyOf(matchedRuleIds);
        steps = List.copyOf(steps);
    }

    public record Step(String stepId, int order, String phase, String actionType, boolean automated, String title,
                       String description) {
    }
}
