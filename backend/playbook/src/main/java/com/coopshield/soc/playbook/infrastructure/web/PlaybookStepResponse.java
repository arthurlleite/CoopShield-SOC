package com.coopshield.soc.playbook.infrastructure.web;

import com.coopshield.soc.playbook.domain.PlaybookStep;

public record PlaybookStepResponse(
        String stepId, int order, String phase, String actionType, boolean automated, String title,
        String description
) {

    public static PlaybookStepResponse from(PlaybookStep step) {
        return new PlaybookStepResponse(step.id(), step.order(), step.phase().name(), step.actionType().name(),
                step.automated(), step.title(), step.description());
    }
}
