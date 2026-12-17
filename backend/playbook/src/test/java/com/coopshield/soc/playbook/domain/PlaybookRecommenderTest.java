package com.coopshield.soc.playbook.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PlaybookRecommenderTest {

    private final PlaybookRecommender recommender = new PlaybookRecommender();

    private final List<Playbook> catalog = List.of(
            TestPlaybooks.playbook("playbook-a", List.of("RULE-001", "RULE-002")),
            TestPlaybooks.playbook("playbook-b", List.of("RULE-001")),
            TestPlaybooks.playbook("playbook-c", List.of("RULE-009")),
            TestPlaybooks.playbook("playbook-d", List.of("RULE-001", "RULE-002")));

    @Test
    void ranksByCoveredRulesThenHintsThenId() {
        List<PlaybookRecommendation> result = recommender.recommend(
                catalog, List.of("RULE-001", "RULE-002"), List.of("playbook-d"));

        assertThat(result).extracting(r -> r.playbook().id())
                .containsExactly("playbook-d", "playbook-a", "playbook-b");
        assertThat(result.get(0).matchedRuleIds()).containsExactly("RULE-001", "RULE-002");
        assertThat(result.get(0).hintCount()).isEqualTo(1);
        assertThat(result.get(0).rationale()).contains("Cobre 2 regra(s)").contains("1 alerta(s)");
    }

    @Test
    void tiesAreBrokenByIdForDeterminism() {
        List<PlaybookRecommendation> result = recommender.recommend(catalog, List.of("RULE-002"), List.of());

        assertThat(result).extracting(r -> r.playbook().id()).containsExactly("playbook-a", "playbook-d");
    }

    @Test
    void hintedPlaybookIsRecommendedEvenWithoutRuleCoverage() {
        List<PlaybookRecommendation> result = recommender.recommend(catalog, List.of("RULE-050"), List.of("playbook-c"));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).playbook().id()).isEqualTo("playbook-c");
        assertThat(result.get(0).matchedRuleIds()).isEmpty();
        assertThat(result.get(0).rationale()).contains("Não cobre");
    }

    @Test
    void duplicateRuleIdsAreCountedOnce() {
        List<PlaybookRecommendation> result = recommender.recommend(
                catalog, List.of("RULE-009", "RULE-009"), List.of());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).matchedRuleIds()).containsExactly("RULE-009");
    }

    @Test
    void noCoverageAndNoHintsProducesNoRecommendation() {
        assertThat(recommender.recommend(catalog, List.of("RULE-050"), List.of())).isEmpty();
    }
}
