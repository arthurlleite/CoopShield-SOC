package com.coopshield.soc.playbook.domain;

import java.util.List;

/** Fabricas de playbooks validos para os testes deste modulo. */
public final class TestPlaybooks {

    private TestPlaybooks() {
    }

    public static PlaybookStep step(String id, int order, ResponsePhase phase, PlaybookActionType actionType) {
        return new PlaybookStep(id, order, phase, actionType, "Titulo " + id, "Descricao " + id);
    }

    public static Playbook playbook(String id, List<String> ruleIds) {
        return new Playbook(id, "Nome " + id, "Descricao " + id, "scenario", "1.0.0", List.of("T1078 - Valid Accounts"),
                ruleIds, List.of(
                        step("analisar", 1, ResponsePhase.DETECTION_AND_ANALYSIS, PlaybookActionType.MANUAL_CHECKLIST),
                        step("bloquear-conta", 2, ResponsePhase.CONTAINMENT, PlaybookActionType.BLOCK_ACCOUNT),
                        step("licoes", 3, ResponsePhase.POST_INCIDENT, PlaybookActionType.MANUAL_CHECKLIST)));
    }
}
