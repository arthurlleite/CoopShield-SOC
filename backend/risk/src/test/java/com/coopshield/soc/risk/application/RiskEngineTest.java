package com.coopshield.soc.risk.application;

import com.coopshield.soc.risk.domain.RiskAssessment;
import com.coopshield.soc.risk.domain.RiskInput;
import com.coopshield.soc.risk.domain.RiskScoreCalculator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RiskEngineTest {

    @Mock
    private ActorRiskHistory history;

    @Mock
    private RiskAssessmentRepository repository;

    @Mock
    private RiskAssessmentPublisher publisher;

    private RiskEngine engine;

    @BeforeEach
    void setUp() {
        engine = new RiskEngine(new RiskScoreCalculator(), history, repository, publisher);
    }

    private RiskInput input(String actorUserId, Instant detectedAt) {
        return new RiskInput(
                UUID.randomUUID(), "RULE-001", "Falhas seguidas de sucesso", actorUserId, 4, 4,
                List.of(UUID.randomUUID().toString()), "HIGH", "Credential Access", "T1110 - Brute Force",
                "playbook-conta-possivelmente-comprometida", UUID.randomUUID().toString(),
                detectedAt);
    }

    @Test
    void queriesRecurrenceBeforeRecordingTheCurrentMatch() {
        Instant now = Instant.parse("2026-08-24T10:00:00Z");
        when(history.countRecent(eq("actor-001"), eq(Duration.ofHours(24)), eq(now))).thenReturn(2);

        RiskAssessment assessment = engine.assess(input("actor-001", now));

        assertThat(assessment.factors()).anySatisfy(factor -> {
            if (factor.name().equals("ACTOR_RECURRENCE")) {
                assertThat(factor.points()).isEqualTo(10); // 2 prior matches * 5
            }
        });

        verify(history).countRecent("actor-001", Duration.ofHours(24), now);
        verify(history).record("actor-001", now);
        verify(repository).save(assessment);
        verify(publisher).publish(assessment);
    }

    @Test
    void recurrenceCountReflectsPriorMatchesOnlyNotTheCurrentOne() {
        Instant firstMatch = Instant.parse("2026-08-24T10:00:00Z");
        Instant secondMatch = Instant.parse("2026-08-24T10:05:00Z");

        when(history.countRecent(eq("actor-002"), any(), eq(firstMatch))).thenReturn(0);
        when(history.countRecent(eq("actor-002"), any(), eq(secondMatch))).thenReturn(1);

        RiskAssessment first = engine.assess(input("actor-002", firstMatch));
        RiskAssessment second = engine.assess(input("actor-002", secondMatch));

        assertThat(factorPoints(first, "ACTOR_RECURRENCE")).isZero();
        assertThat(factorPoints(second, "ACTOR_RECURRENCE")).isEqualTo(5);
    }

    private int factorPoints(RiskAssessment assessment, String name) {
        return assessment.factors().stream()
                .filter(factor -> factor.name().equals(name))
                .findFirst()
                .orElseThrow()
                .points();
    }
}
