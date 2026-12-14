package com.coopshield.soc.playbook.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SimulatedStepResultTest {

    private final Playbook playbook = TestPlaybooks.playbook("playbook-teste", List.of("RULE-001"));

    @Test
    void automatedStepIsExplicitlySimulated() {
        SimulatedStepResult result = SimulatedStepResult.of(playbook, playbook.step("bloquear-conta").orElseThrow());

        assertThat(result.simulated()).isTrue();
        assertThat(result.automated()).isTrue();
        assertThat(result.outcome()).startsWith("[SIMULADO]").contains("Nenhuma acao real foi executada");
        assertThat(result.phase()).isEqualTo(ResponsePhase.CONTAINMENT);
    }

    @Test
    void manualStepIsRecordedAsChecklistItem() {
        SimulatedStepResult result = SimulatedStepResult.of(playbook, playbook.step("analisar").orElseThrow());

        assertThat(result.automated()).isFalse();
        assertThat(result.outcome()).startsWith("[CHECKLIST]").contains("Titulo analisar");
    }

    @Test
    void aNonSimulatedResultCannotBeConstructed() {
        assertThatThrownBy(() -> new SimulatedStepResult("playbook-teste", "N", "s", "T", ResponsePhase.CONTAINMENT,
                PlaybookActionType.BLOCK_ACCOUNT, true, false, "real"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
