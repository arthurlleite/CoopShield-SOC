package com.coopshield.soc.detection.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Invariantes do modelo de regra carregado de YAML (ADR-006): campos
 * obrigatorios, colecoes defensivamente copiadas e o filtro por tipo de
 * evento usado pelo motor antes de chamar o avaliador.
 */
class DetectionRuleTest {

    @Test
    void appliesOnlyToEnabledRulesAndListedEventTypes() {
        DetectionRule enabled = rule("DR-001", true, List.of("authentication.login.failure"));
        DetectionRule disabled = rule("DR-002", false, List.of("authentication.login.failure"));

        assertThat(enabled.appliesTo("authentication.login.failure")).isTrue();
        assertThat(enabled.appliesTo("authentication.login.success")).isFalse();
        assertThat(disabled.appliesTo("authentication.login.failure")).isFalse();
    }

    @Test
    void defaultsOptionalCollectionsToEmpty() {
        DetectionRule rule = new DetectionRule("DR-003", "Regra sintetica", "descricao", true,
                List.of("api.request"), "THRESHOLD_COUNT", null, Duration.ofMinutes(5), 3,
                Severity.MEDIUM, 40, "TA0006", "T1110", "PB-01", "1.0", "notas", null,
                "synthetic-author", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2));

        assertThat(rule.conditions()).isEmpty();
        assertThat(rule.references()).isEmpty();
    }

    @Test
    void copiesCollectionsDefensively() {
        List<String> eventTypes = new ArrayList<>(List.of("api.request"));
        DetectionRule rule = rule("DR-004", true, eventTypes);
        eventTypes.add("api.response");

        assertThat(rule.eventTypes()).containsExactly("api.request");
        assertThatThrownBy(() -> rule.eventTypes().add("x")).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> rule.conditions().put("k", "v")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsBlankIdAndEmptyEventTypes() {
        assertThatThrownBy(() -> rule(" ", true, List.of("api.request")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("id");
        assertThatThrownBy(() -> rule("DR-005", true, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("eventTypes");
    }

    @Test
    void rejectsMissingMandatoryFields() {
        assertThatThrownBy(() -> rule(null, true, List.of("api.request")))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("id");
        assertThatThrownBy(() -> rule("DR-006", true, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("eventTypes");
    }

    @Test
    void invalidRuleExceptionNamesTheResource() {
        InvalidDetectionRuleException exception =
                new InvalidDetectionRuleException("detection-rules/dr-001.yml", "threshold ausente");

        assertThat(exception).hasMessage("Invalid detection rule in detection-rules/dr-001.yml: threshold ausente");
    }

    private static DetectionRule rule(String id, boolean enabled, List<String> eventTypes) {
        return new DetectionRule(id, "Regra sintetica", "descricao", enabled, eventTypes, "THRESHOLD_COUNT",
                Map.of("outcome", "FAILURE"), Duration.ofMinutes(5), 3, Severity.HIGH, 60, "TA0006", "T1110",
                "PB-01", "1.0", "notas", List.of("https://attack.mitre.org/techniques/T1110/"),
                "synthetic-author", LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2));
    }
}
