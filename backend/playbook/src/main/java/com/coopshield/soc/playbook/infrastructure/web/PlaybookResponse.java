package com.coopshield.soc.playbook.infrastructure.web;

import com.coopshield.soc.playbook.domain.Playbook;

import java.util.List;

public record PlaybookResponse(
        String playbookId, String name, String description, String scenario, String version,
        List<String> mitreTechniques, List<String> applicableRuleIds, List<PlaybookStepResponse> steps
) {

    public static PlaybookResponse from(Playbook playbook) {
        return new PlaybookResponse(playbook.id(), playbook.name(), playbook.description(), playbook.scenario(),
                playbook.version(), playbook.mitreTechniques(), playbook.applicableRuleIds(),
                playbook.steps().stream().map(PlaybookStepResponse::from).toList());
    }
}
