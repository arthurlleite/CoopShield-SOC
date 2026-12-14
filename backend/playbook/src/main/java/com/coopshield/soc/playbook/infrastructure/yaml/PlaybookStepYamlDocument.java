package com.coopshield.soc.playbook.infrastructure.yaml;

public record PlaybookStepYamlDocument(
        String id,
        Integer order,
        String phase,
        String actionType,
        String title,
        String description
) {
}
