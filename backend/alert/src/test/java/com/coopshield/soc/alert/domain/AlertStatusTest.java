package com.coopshield.soc.alert.domain;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Instant;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Cobre todas as 36 combinacoes origem x destino da maquina de estados de
 * alertas: as permitidas sao aplicadas, todas as demais rejeitadas.
 */
class AlertStatusTest {

    private static final Set<String> ALLOWED = Set.of(
            "NEW>ACKNOWLEDGED",
            "ACKNOWLEDGED>IN_TRIAGE", "ACKNOWLEDGED>ESCALATED", "ACKNOWLEDGED>FALSE_POSITIVE",
            "IN_TRIAGE>ESCALATED", "IN_TRIAGE>RESOLVED", "IN_TRIAGE>FALSE_POSITIVE",
            "ESCALATED>RESOLVED",
            "RESOLVED>IN_TRIAGE",
            "FALSE_POSITIVE>IN_TRIAGE");

    static Stream<Arguments> allPairs() {
        return Arrays.stream(AlertStatus.values()).flatMap(from -> Arrays.stream(AlertStatus.values())
                .map(to -> Arguments.of(from, to, ALLOWED.contains(from + ">" + to))));
    }

    @ParameterizedTest(name = "{0} -> {1} allowed={2}")
    @MethodSource("allPairs")
    void transitionTableMatchesTheDocumentedStateMachine(AlertStatus from, AlertStatus to, boolean allowed) {
        assertThat(from.canTransitionTo(to)).isEqualTo(allowed);
    }

    @ParameterizedTest(name = "{0} -> {1} allowed={2}")
    @MethodSource("allPairs")
    void alertAppliesAllowedTransitionsAndRejectsAllOthers(AlertStatus from, AlertStatus to, boolean allowed) {
        Alert alert = AlertFixtures.alertIn(from);
        Instant at = Instant.parse("2026-08-24T11:00:00Z");

        if (allowed) {
            Alert moved = alert.transitionTo(to, "analyst", "justificativa", at);
            assertThat(moved.status()).isEqualTo(to);
            assertThat(moved.history()).last().satisfies(entry -> {
                assertThat(entry.fromStatus()).isEqualTo(from);
                assertThat(entry.toStatus()).isEqualTo(to);
                assertThat(entry.actor()).isEqualTo("analyst");
                assertThat(entry.at()).isEqualTo(at);
                assertThat(entry.reason()).isEqualTo("justificativa");
            });
        } else {
            assertThatThrownBy(() -> alert.transitionTo(to, "analyst", "justificativa", at))
                    .isInstanceOf(IllegalAlertTransitionException.class);
        }
    }

    @ParameterizedTest(name = "{0} -> {1} manual={2}")
    @CsvSource({
            "NEW,ACKNOWLEDGED,true",
            "ACKNOWLEDGED,IN_TRIAGE,true",
            "ACKNOWLEDGED,ESCALATED,false",
            "ACKNOWLEDGED,FALSE_POSITIVE,true",
            "IN_TRIAGE,ESCALATED,false",
            "IN_TRIAGE,RESOLVED,true",
            "IN_TRIAGE,FALSE_POSITIVE,true",
            "ESCALATED,RESOLVED,false",
            "RESOLVED,IN_TRIAGE,true",
            "FALSE_POSITIVE,IN_TRIAGE,true"
    })
    void escalationIsNeverAManualTransition(AlertStatus from, AlertStatus to, boolean manual) {
        assertThat(from.canTransitionManuallyTo(to)).isEqualTo(manual);
        assertThat(from.manualTargets().contains(to)).isEqualTo(manual);
    }

    @ParameterizedTest
    @EnumSource(AlertStatus.class)
    void activeAndClosedAreDisjoint(AlertStatus status) {
        assertThat(status.active() && status.closed()).isFalse();
        assertThat(status.active()).isEqualTo(Set.of(AlertStatus.NEW, AlertStatus.ACKNOWLEDGED,
                AlertStatus.IN_TRIAGE).contains(status));
    }

    @ParameterizedTest(name = "{0} -> {1} requiresReason={2}")
    @CsvSource({
            "NEW,ACKNOWLEDGED,false",
            "ACKNOWLEDGED,IN_TRIAGE,false",
            "ACKNOWLEDGED,ESCALATED,false",
            "ACKNOWLEDGED,FALSE_POSITIVE,true",
            "IN_TRIAGE,RESOLVED,true",
            "IN_TRIAGE,FALSE_POSITIVE,true",
            "ESCALATED,RESOLVED,true",
            "RESOLVED,IN_TRIAGE,true",
            "FALSE_POSITIVE,IN_TRIAGE,true"
    })
    void closingAndReopeningRequireAReason(AlertStatus from, AlertStatus to, boolean requiresReason) {
        assertThat(from.requiresReasonToReach(to)).isEqualTo(requiresReason);
        Alert alert = AlertFixtures.alertIn(from);
        if (requiresReason) {
            assertThatThrownBy(() -> alert.transitionTo(to, "analyst", "  ", Instant.now()))
                    .isInstanceOf(InvalidAlertCommandException.class);
        } else {
            assertThat(alert.transitionTo(to, "analyst", null, Instant.now()).status()).isEqualTo(to);
        }
    }
}
