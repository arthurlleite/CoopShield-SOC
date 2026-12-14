package com.coopshield.soc.playbook.application;

import com.coopshield.soc.playbook.domain.PlaybookRecommender;
import com.coopshield.soc.playbook.domain.SimulatedStepResult;
import com.coopshield.soc.playbook.domain.TestPlaybooks;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PlaybookCatalogTest {

    private final PlaybookCatalog catalog = new PlaybookCatalog(List.of(
            TestPlaybooks.playbook("playbook-b", List.of("RULE-002")),
            TestPlaybooks.playbook("playbook-a", List.of("RULE-001"))), new PlaybookRecommender());

    @Test
    void listsPlaybooksSortedById() {
        assertThat(catalog.findAll()).extracting(p -> p.id()).containsExactly("playbook-a", "playbook-b");
        assertThat(catalog.findById("playbook-b")).isPresent();
        assertThat(catalog.findById("playbook-x")).isEmpty();
    }

    @Test
    void rejectsDuplicatePlaybookIds() {
        assertThatThrownBy(() -> new PlaybookCatalog(List.of(
                TestPlaybooks.playbook("playbook-a", List.of("RULE-001")),
                TestPlaybooks.playbook("playbook-a", List.of("RULE-002"))), new PlaybookRecommender()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void recommendsByRuleIds() {
        assertThat(catalog.recommend(List.of("RULE-002"), List.of()))
                .extracting(r -> r.playbook().id()).containsExactly("playbook-b");
    }

    @Test
    void simulatesAKnownStep() {
        SimulatedStepResult result = catalog.simulateStep("playbook-a", "bloquear-conta");

        assertThat(result.simulated()).isTrue();
        assertThat(result.playbookId()).isEqualTo("playbook-a");
    }

    @Test
    void unknownPlaybookOrStepIsRejected() {
        assertThatThrownBy(() -> catalog.simulateStep("playbook-x", "bloquear-conta"))
                .isInstanceOf(PlaybookNotFoundException.class);
        assertThatThrownBy(() -> catalog.simulateStep("playbook-a", "passo-x"))
                .isInstanceOf(PlaybookNotFoundException.class);
    }
}
