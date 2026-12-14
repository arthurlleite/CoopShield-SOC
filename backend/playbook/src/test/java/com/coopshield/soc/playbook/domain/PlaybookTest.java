package com.coopshield.soc.playbook.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static com.coopshield.soc.playbook.domain.TestPlaybooks.step;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PlaybookTest {

    private Playbook withSteps(List<PlaybookStep> steps) {
        return new Playbook("playbook-teste", "Nome", "Descricao", "scenario", "1.0.0",
                List.of("T1078 - Valid Accounts"), List.of("RULE-001"), steps);
    }

    @Test
    void validPlaybookExposesStepsByIdAndAutomationFlag() {
        Playbook playbook = TestPlaybooks.playbook("playbook-teste", List.of("RULE-001"));

        assertThat(playbook.step("bloquear-conta")).hasValueSatisfying(step -> assertThat(step.automated()).isTrue());
        assertThat(playbook.step("analisar")).hasValueSatisfying(step -> assertThat(step.automated()).isFalse());
        assertThat(playbook.step("inexistente")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"teste", "playbook-", "playbook_teste", "Playbook-Teste", "playbook-teste-"})
    void rejectsMalformedPlaybookId(String id) {
        assertThatThrownBy(() -> new Playbook(id, "Nome", "Descricao", "scenario", "1.0.0",
                List.of("T1078"), List.of("RULE-001"),
                List.of(step("a", 1, ResponsePhase.CONTAINMENT, PlaybookActionType.BLOCK_ACCOUNT))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"RULE-1", "rule-001", "RULE-0001", ""})
    void rejectsMalformedRuleIds(String ruleId) {
        assertThatThrownBy(() -> new Playbook("playbook-teste", "Nome", "Descricao", "scenario", "1.0.0",
                List.of("T1078"), List.of(ruleId),
                List.of(step("a", 1, ResponsePhase.CONTAINMENT, PlaybookActionType.BLOCK_ACCOUNT))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsEmptyRuleIdsTechniquesOrSteps() {
        List<PlaybookStep> steps = List.of(step("a", 1, ResponsePhase.CONTAINMENT, PlaybookActionType.BLOCK_ACCOUNT));
        assertThatThrownBy(() -> new Playbook("playbook-teste", "N", "D", "s", "1", List.of("T1078"), List.of(), steps))
                .hasMessageContaining("applicableRuleIds");
        assertThatThrownBy(() -> new Playbook("playbook-teste", "N", "D", "s", "1", List.of(), List.of("RULE-001"), steps))
                .hasMessageContaining("mitreTechniques");
        assertThatThrownBy(() -> withSteps(List.of())).hasMessageContaining("steps");
        assertThatThrownBy(() -> new Playbook("playbook-teste", " ", "D", "s", "1", List.of("T1078"),
                List.of("RULE-001"), steps)).hasMessageContaining("name");
        assertThatThrownBy(() -> new Playbook("playbook-teste", "N", "D", "s", "1", List.of("T1078"),
                List.of("RULE-001", "RULE-001"), steps)).hasMessageContaining("duplicates");
    }

    @Test
    void rejectsDuplicateStepIds() {
        assertThatThrownBy(() -> withSteps(List.of(
                step("a", 1, ResponsePhase.CONTAINMENT, PlaybookActionType.BLOCK_ACCOUNT),
                step("a", 2, ResponsePhase.RECOVERY, PlaybookActionType.MANUAL_CHECKLIST))))
                .hasMessageContaining("duplicate step id");
    }

    @Test
    void rejectsGapsOrOutOfOrderStepNumbers() {
        assertThatThrownBy(() -> withSteps(List.of(
                step("a", 1, ResponsePhase.CONTAINMENT, PlaybookActionType.BLOCK_ACCOUNT),
                step("b", 3, ResponsePhase.RECOVERY, PlaybookActionType.MANUAL_CHECKLIST))))
                .hasMessageContaining("1..n");
        assertThatThrownBy(() -> withSteps(List.of(
                step("a", 2, ResponsePhase.CONTAINMENT, PlaybookActionType.BLOCK_ACCOUNT),
                step("b", 1, ResponsePhase.RECOVERY, PlaybookActionType.MANUAL_CHECKLIST))))
                .hasMessageContaining("1..n");
    }

    @Test
    void rejectsPhasesOutOfNistOrder() {
        assertThatThrownBy(() -> withSteps(List.of(
                step("a", 1, ResponsePhase.CONTAINMENT, PlaybookActionType.BLOCK_ACCOUNT),
                step("b", 2, ResponsePhase.DETECTION_AND_ANALYSIS, PlaybookActionType.MANUAL_CHECKLIST))))
                .hasMessageContaining("NIST");
    }

    @Test
    void stepRejectsInvalidFields() {
        assertThatThrownBy(() -> new PlaybookStep("Passo Invalido", 1, ResponsePhase.CONTAINMENT,
                PlaybookActionType.BLOCK_ACCOUNT, "T", "D")).hasMessageContaining("kebab-case");
        assertThatThrownBy(() -> new PlaybookStep("a", 0, ResponsePhase.CONTAINMENT,
                PlaybookActionType.BLOCK_ACCOUNT, "T", "D")).hasMessageContaining("order");
        assertThatThrownBy(() -> new PlaybookStep("a", 1, ResponsePhase.CONTAINMENT,
                PlaybookActionType.BLOCK_ACCOUNT, " ", "D")).hasMessageContaining("title");
        assertThatThrownBy(() -> new PlaybookStep("a", 1, ResponsePhase.CONTAINMENT,
                PlaybookActionType.BLOCK_ACCOUNT, "T", " ")).hasMessageContaining("description");
    }

    @ParameterizedTest
    @EnumSource(value = PlaybookActionType.class, names = "MANUAL_CHECKLIST", mode = EnumSource.Mode.EXCLUDE)
    void everyNonManualActionIsAnAutomatedSimulationWithADescribedEffect(PlaybookActionType actionType) {
        assertThat(actionType.automated()).isTrue();
        assertThat(actionType.simulatedEffect()).isNotBlank();
    }

    @Test
    void manualChecklistIsNotAutomated() {
        assertThat(PlaybookActionType.MANUAL_CHECKLIST.automated()).isFalse();
        assertThat(PlaybookActionType.MANUAL_CHECKLIST.simulatedEffect()).isNull();
    }
}
