package com.coopshield.soc.app;

import com.coopshield.soc.detection.domain.DetectionRule;
import com.coopshield.soc.detection.infrastructure.yaml.DetectionRuleYamlLoader;
import com.coopshield.soc.playbook.domain.Playbook;
import com.coopshield.soc.playbook.infrastructure.yaml.PlaybookYamlLoader;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Teste unitario (sem containers) que amarra os dois catalogos YAML: o
 * {@code recommendedPlaybook} de cada regra de deteccao precisa existir no
 * catalogo de playbooks e listar a regra em {@code applicableRuleIds}, e
 * toda regra aplicavel citada por um playbook precisa existir. So o modulo
 * {@code app} enxerga os dois modulos ao mesmo tempo.
 */
class PlaybookCatalogConsistencyTest {

    private final List<DetectionRule> rules = new DetectionRuleYamlLoader().loadAll();
    private final Map<String, Playbook> playbooks = new PlaybookYamlLoader().loadAll().stream()
            .collect(Collectors.toMap(Playbook::id, Function.identity()));

    @Test
    void everyDetectionRuleRecommendsAnExistingPlaybookThatCoversIt() {
        assertThat(rules).hasSize(15);
        for (DetectionRule rule : rules) {
            Playbook playbook = playbooks.get(rule.recommendedPlaybook());
            assertThat(playbook).as("playbook %s of %s", rule.recommendedPlaybook(), rule.id()).isNotNull();
            assertThat(playbook.applicableRuleIds()).as(rule.id()).contains(rule.id());
        }
    }

    @Test
    void everyRuleCitedByAPlaybookExists() {
        List<String> ruleIds = rules.stream().map(DetectionRule::id).toList();
        for (Playbook playbook : playbooks.values()) {
            assertThat(ruleIds).as(playbook.id()).containsAll(playbook.applicableRuleIds());
        }
    }
}
