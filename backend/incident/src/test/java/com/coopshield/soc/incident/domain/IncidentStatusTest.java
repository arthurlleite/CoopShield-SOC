package com.coopshield.soc.incident.domain;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Instant;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Cobre todas as 36 combinacoes origem x destino do ciclo de vida de
 * incidentes: as permitidas sao aplicadas, todas as demais rejeitadas.
 */
class IncidentStatusTest {

    private static final Set<String> ALLOWED = Set.of(
            "OPEN>INVESTIGATING",
            "INVESTIGATING>CONTAINED", "INVESTIGATING>CLOSED",
            "CONTAINED>ERADICATED",
            "ERADICATED>RECOVERED",
            "RECOVERED>CLOSED");

    static Stream<Arguments> allPairs() {
        return Arrays.stream(IncidentStatus.values()).flatMap(from -> Arrays.stream(IncidentStatus.values())
                .map(to -> Arguments.of(from, to, ALLOWED.contains(from + ">" + to))));
    }

    @ParameterizedTest(name = "{0} -> {1} allowed={2}")
    @MethodSource("allPairs")
    void transitionTableMatchesTheDocumentedLifecycle(IncidentStatus from, IncidentStatus to, boolean allowed) {
        assertThat(from.canTransitionTo(to)).isEqualTo(allowed);
        assertThat(from.allowedTargets().contains(to)).isEqualTo(allowed);
    }

    @ParameterizedTest(name = "{0} -> {1} allowed={2}")
    @MethodSource("allPairs")
    void incidentAppliesAllowedTransitionsAndRejectsAllOthers(IncidentStatus from, IncidentStatus to,
                                                              boolean allowed) {
        Incident incident = IncidentFixtures.incidentIn(from);
        Instant at = Instant.parse("2026-08-24T12:00:00Z");
        IncidentClassification classification = from == IncidentStatus.INVESTIGATING
                ? IncidentClassification.FALSE_POSITIVE : IncidentClassification.TRUE_POSITIVE;

        if (allowed) {
            Incident moved = incident.transitionTo(to, "ana", "motivo", classification, "Resumo da resolucao", at);
            assertThat(moved.status()).isEqualTo(to);
            assertThat(moved.updatedAt()).isEqualTo(at);
            assertThat(moved.timeline()).last().satisfies(entry -> {
                assertThat(entry.type()).isEqualTo(TimelineEntryType.STATUS_CHANGED);
                assertThat(entry.message()).contains(from.name()).contains(to.name()).contains("motivo");
            });
        } else {
            assertThatThrownBy(() -> incident.transitionTo(to, "ana", "motivo", classification, "Resumo", at))
                    .isInstanceOf(IllegalIncidentTransitionException.class);
        }
    }

    @ParameterizedTest
    @EnumSource(IncidentStatus.class)
    void responseActionsOnlyDuringActiveHandling(IncidentStatus status) {
        boolean expected = status != IncidentStatus.OPEN && status != IncidentStatus.CLOSED;
        assertThat(status.acceptsResponseActions()).isEqualTo(expected);
        assertThat(status.open()).isEqualTo(status != IncidentStatus.CLOSED);
    }
}
