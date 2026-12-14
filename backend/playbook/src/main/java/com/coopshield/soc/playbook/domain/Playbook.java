package com.coopshield.soc.playbook.domain;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Playbook defensivo simulado para uma familia de cenarios (RF-15). As
 * invariantes abaixo sao verificadas na construcao, de modo que um YAML
 * invalido derruba a inicializacao (falha rapida) em vez de produzir um
 * playbook inexecutavel em plena investigacao:
 * <ul>
 *   <li>identificador {@code playbook-*} em kebab-case;</li>
 *   <li>ao menos uma tecnica MITRE e uma regra aplicavel ({@code RULE-NNN});</li>
 *   <li>passos com identificadores unicos e ordem 1..n sem lacunas;</li>
 *   <li>fases NIST SP 800-61 em ordem nao decrescente ao longo dos passos.</li>
 * </ul>
 */
public record Playbook(
        String id,
        String name,
        String description,
        String scenario,
        String version,
        List<String> mitreTechniques,
        List<String> applicableRuleIds,
        List<PlaybookStep> steps
) {

    private static final Pattern PLAYBOOK_ID = Pattern.compile("playbook-[a-z0-9]+(-[a-z0-9]+)*");
    private static final Pattern RULE_ID = Pattern.compile("RULE-\\d{3}");

    public Playbook {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(description, "description must not be null");
        Objects.requireNonNull(scenario, "scenario must not be null");
        Objects.requireNonNull(version, "version must not be null");
        Objects.requireNonNull(mitreTechniques, "mitreTechniques must not be null");
        Objects.requireNonNull(applicableRuleIds, "applicableRuleIds must not be null");
        Objects.requireNonNull(steps, "steps must not be null");
        if (!PLAYBOOK_ID.matcher(id).matches()) {
            throw new IllegalArgumentException("playbook id must match playbook-<kebab-case>: " + id);
        }
        requireNonBlank(name, "name");
        requireNonBlank(description, "description");
        requireNonBlank(scenario, "scenario");
        requireNonBlank(version, "version");
        if (mitreTechniques.isEmpty() || mitreTechniques.stream().anyMatch(t -> t == null || t.isBlank())) {
            throw new IllegalArgumentException("mitreTechniques must contain at least one non-blank technique");
        }
        if (applicableRuleIds.isEmpty()) {
            throw new IllegalArgumentException("applicableRuleIds must not be empty");
        }
        for (String ruleId : applicableRuleIds) {
            if (ruleId == null || !RULE_ID.matcher(ruleId).matches()) {
                throw new IllegalArgumentException("invalid rule id: " + ruleId);
            }
        }
        if (new HashSet<>(applicableRuleIds).size() != applicableRuleIds.size()) {
            throw new IllegalArgumentException("applicableRuleIds must not contain duplicates");
        }
        validateSteps(steps);
        mitreTechniques = List.copyOf(mitreTechniques);
        applicableRuleIds = List.copyOf(applicableRuleIds);
        steps = List.copyOf(steps);
    }

    public Optional<PlaybookStep> step(String stepId) {
        return steps.stream().filter(step -> step.id().equals(stepId)).findFirst();
    }

    private static void validateSteps(List<PlaybookStep> steps) {
        if (steps.isEmpty()) {
            throw new IllegalArgumentException("steps must not be empty");
        }
        Set<String> ids = new HashSet<>();
        ResponsePhase previousPhase = null;
        for (int index = 0; index < steps.size(); index++) {
            PlaybookStep step = Objects.requireNonNull(steps.get(index), "step must not be null");
            if (!ids.add(step.id())) {
                throw new IllegalArgumentException("duplicate step id: " + step.id());
            }
            if (step.order() != index + 1) {
                throw new IllegalArgumentException("step orders must be 1..n without gaps; step " + step.id()
                        + " has order " + step.order() + " at position " + (index + 1));
            }
            if (previousPhase != null && step.phase().compareTo(previousPhase) < 0) {
                throw new IllegalArgumentException("step " + step.id() + " phase " + step.phase()
                        + " comes before previous phase " + previousPhase + " (NIST SP 800-61 order)");
            }
            previousPhase = step.phase();
        }
    }

    private static void requireNonBlank(String value, String field) {
        if (value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
