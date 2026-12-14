package com.coopshield.soc.detection.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Uma correspondencia so e explicavel se carregar evidencias: o record
 * recusa lista vazia e protege a lista recebida contra alteracoes.
 */
class DetectionMatchTest {

    @Test
    void keepsAnImmutableCopyOfTheEvidence() {
        List<String> evidence = new ArrayList<>(List.of("evt-1", "evt-2"));
        DetectionMatch match = match(evidence);
        evidence.add("evt-3");

        assertThat(match.evidenceEventIds()).containsExactly("evt-1", "evt-2");
        assertThatThrownBy(() -> match.evidenceEventIds().add("evt-4"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsMatchWithoutEvidence() {
        assertThatThrownBy(() -> match(List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("evidenceEventIds");
    }

    @Test
    void rejectsNullEvidence() {
        assertThatThrownBy(() -> match(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("evidenceEventIds");
    }

    private static DetectionMatch match(List<String> evidence) {
        return new DetectionMatch(UUID.randomUUID(), "DR-001", "Regra sintetica", "synthetic-user-01", 5, 3,
                evidence, Severity.HIGH, 60, "TA0006", "T1110", "PB-01", "corr-1",
                Instant.parse("2026-01-01T10:00:00Z"));
    }
}
