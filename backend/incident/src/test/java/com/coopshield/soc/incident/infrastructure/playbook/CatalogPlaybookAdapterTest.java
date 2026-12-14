package com.coopshield.soc.incident.infrastructure.playbook;

import com.coopshield.soc.incident.application.RecommendedPlaybook;
import com.coopshield.soc.incident.application.SimulatedPlaybookStep;
import com.coopshield.soc.incident.application.UnknownPlaybookStepException;
import com.coopshield.soc.playbook.application.PlaybookCatalog;
import com.coopshield.soc.playbook.domain.PlaybookRecommender;
import com.coopshield.soc.playbook.infrastructure.yaml.PlaybookYamlLoader;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Usa o catalogo real (YAML do modulo playbook) atras da porta do incidente. */
class CatalogPlaybookAdapterTest {

    private final CatalogPlaybookAdapter adapter = new CatalogPlaybookAdapter(
            new PlaybookCatalog(new PlaybookYamlLoader().loadAll(), new PlaybookRecommender()));

    @Test
    void compromisedAccountScenarioRecommendsTheCompromisedAccountPlaybookFirst() {
        List<RecommendedPlaybook> recommendations = adapter.recommend(List.of("RULE-001", "RULE-003"),
                List.of("playbook-conta-possivelmente-comprometida", "playbook-dispositivo-desconhecido"));

        assertThat(recommendations).isNotEmpty();
        assertThat(recommendations.get(0).rank()).isEqualTo(1);
        assertThat(recommendations).extracting(RecommendedPlaybook::playbookId)
                .contains("playbook-conta-possivelmente-comprometida", "playbook-dispositivo-desconhecido",
                        "playbook-forca-bruta-credenciais");
        assertThat(recommendations.get(0).steps()).isNotEmpty();
    }

    @Test
    void simulatesARealCatalogStep() {
        SimulatedPlaybookStep step = adapter.simulate("playbook-conta-possivelmente-comprometida", "revogar-sessoes");

        assertThat(step.automated()).isTrue();
        assertThat(step.phase()).isEqualTo("CONTAINMENT");
        assertThat(step.outcome()).startsWith("[SIMULADO]");
    }

    @Test
    void unknownStepIsTranslated() {
        assertThatThrownBy(() -> adapter.simulate("playbook-conta-possivelmente-comprometida", "inexistente"))
                .isInstanceOf(UnknownPlaybookStepException.class);
    }
}
