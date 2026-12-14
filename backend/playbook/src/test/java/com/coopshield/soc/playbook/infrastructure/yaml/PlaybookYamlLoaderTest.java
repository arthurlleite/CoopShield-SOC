package com.coopshield.soc.playbook.infrastructure.yaml;

import com.coopshield.soc.playbook.domain.InvalidPlaybookException;
import com.coopshield.soc.playbook.domain.Playbook;
import com.coopshield.soc.playbook.domain.PlaybookStep;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PlaybookYamlLoaderTest {

    private static final String VALID = """
            id: playbook-teste
            name: "Playbook de teste"
            description: "Descricao"
            scenario: "account-compromised"
            version: "1.0.0"
            mitreTechniques: ["T1078 - Valid Accounts"]
            applicableRuleIds: [RULE-001]
            steps:
              - id: analisar
                order: 1
                phase: DETECTION_AND_ANALYSIS
                actionType: MANUAL_CHECKLIST
                title: "Analisar"
                description: "Analisar o alerta"
              - id: bloquear
                order: 2
                phase: CONTAINMENT
                actionType: BLOCK_ACCOUNT
                title: "Bloquear (simulado)"
                description: "Bloquear a conta"
            """;

    private final PlaybookYamlLoader loader = new PlaybookYamlLoader();

    private static Resource yaml(String name, String content) {
        return new ByteArrayResource(content.getBytes(StandardCharsets.UTF_8)) {
            @Override
            public String getFilename() {
                return name;
            }
        };
    }

    @Test
    void shippedCatalogLoadsAndCoversAllFifteenDetectionRules() {
        List<Playbook> playbooks = loader.loadAll();

        assertThat(playbooks).extracting(Playbook::id).containsExactly(
                "playbook-abuso-de-privilegio", "playbook-ameaca-interna", "playbook-conta-possivelmente-comprometida",
                "playbook-dispositivo-desconhecido", "playbook-exportacao-anormal", "playbook-forca-bruta-credenciais",
                "playbook-vazamento-de-dado");
        List<String> coveredRules = playbooks.stream().flatMap(p -> p.applicableRuleIds().stream()).distinct().toList();
        IntStream.rangeClosed(1, 15).mapToObj(n -> String.format("RULE-%03d", n))
                .forEach(ruleId -> assertThat(coveredRules).contains(ruleId));
    }

    @Test
    void everyShippedPlaybookHasAContainmentStepAndBothAutomatedAndManualSteps() {
        for (Playbook playbook : loader.loadAll()) {
            assertThat(playbook.steps()).as(playbook.id())
                    .anyMatch(step -> step.phase().name().equals("CONTAINMENT"))
                    .anyMatch(PlaybookStep::automated)
                    .anyMatch(step -> !step.automated());
            assertThat(playbook.steps().stream().filter(PlaybookStep::automated))
                    .as(playbook.id()).allMatch(step -> step.title().contains("(simulado)"));
        }
    }

    @Test
    void loadsAValidDocument() {
        List<Playbook> playbooks = loader.load(List.of(yaml("ok.yaml", VALID)));

        assertThat(playbooks).hasSize(1);
        assertThat(playbooks.get(0).steps()).hasSize(2);
        assertThat(playbooks.get(0).description()).isEqualTo("Descricao");
    }

    @Test
    void duplicatePlaybookIdsAcrossFilesFailFast() {
        assertThatThrownBy(() -> loader.load(List.of(yaml("a.yaml", VALID), yaml("b.yaml", VALID))))
                .isInstanceOf(InvalidPlaybookException.class)
                .hasMessageContaining("b.yaml")
                .hasMessageContaining("duplicate playbook id");
    }

    static Stream<Arguments> invalidDocuments() {
        return Stream.of(
                Arguments.of("unknown field", VALID.replace("version:", "versao:"), "could not parse"),
                Arguments.of("missing steps", VALID.substring(0, VALID.indexOf("steps:")), "steps must not be empty"),
                Arguments.of("invalid phase", VALID.replace("phase: CONTAINMENT", "phase: CONTENCAO"), "invalid phase"),
                Arguments.of("invalid action", VALID.replace("BLOCK_ACCOUNT", "DELETE_EVERYTHING"), "invalid actionType"),
                Arguments.of("missing order", VALID.replace("    order: 2\n", ""), "order is required"),
                Arguments.of("phase regression", VALID.replace("phase: DETECTION_AND_ANALYSIS", "phase: RECOVERY"), "NIST"),
                Arguments.of("bad rule id", VALID.replace("[RULE-001]", "[R1]"), "invalid rule id"),
                Arguments.of("bad playbook id", VALID.replace("id: playbook-teste", "id: teste"), "playbook id"),
                Arguments.of("missing name", VALID.replace("name: \"Playbook de teste\"\n", ""), "name"),
                Arguments.of("malformed yaml", "id: [unterminated", "could not parse"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidDocuments")
    void invalidDocumentsFailFastWithTheResourceName(String description, String content, String expectedMessage) {
        assertThatThrownBy(() -> loader.load(List.of(yaml("invalid.yaml", content))))
                .isInstanceOf(InvalidPlaybookException.class)
                .hasMessageContaining("invalid.yaml")
                .hasMessageContaining(expectedMessage);
    }

    @Test
    void emptyLocationFailsFast() {
        assertThatThrownBy(() -> new PlaybookYamlLoader("classpath:does-not-exist/*.yaml").loadAll())
                .isInstanceOf(IllegalStateException.class);
    }
}
