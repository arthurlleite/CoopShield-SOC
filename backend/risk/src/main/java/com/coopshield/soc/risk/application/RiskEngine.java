package com.coopshield.soc.risk.application;

import com.coopshield.soc.risk.domain.RiskAssessment;
import com.coopshield.soc.risk.domain.RiskInput;
import com.coopshield.soc.risk.domain.RiskScoreCalculator;

import java.time.Duration;

/**
 * Orquestra a avaliacao de risco de uma correspondencia de regra recebida de
 * {@code security.detection-alerts}: consulta a reincidencia do ator
 * ANTES de registrar a correspondencia atual (mesmo padrao de
 * {@code DetectionEngine} — cada avaliacao ve apenas o que aconteceu antes
 * dela), calcula a pontuacao, persiste e publica.
 */
public class RiskEngine {

    private static final Duration RECURRENCE_WINDOW = Duration.ofHours(24);

    private final RiskScoreCalculator calculator;
    private final ActorRiskHistory history;
    private final RiskAssessmentRepository repository;
    private final RiskAssessmentPublisher publisher;

    public RiskEngine(RiskScoreCalculator calculator, ActorRiskHistory history,
                       RiskAssessmentRepository repository, RiskAssessmentPublisher publisher) {
        this.calculator = calculator;
        this.history = history;
        this.repository = repository;
        this.publisher = publisher;
    }

    public RiskAssessment assess(RiskInput input) {
        int priorMatchCount = history.countRecent(input.actorUserId(), RECURRENCE_WINDOW, input.detectedAt());

        RiskAssessment assessment = calculator.calculate(input, priorMatchCount);

        history.record(input.actorUserId(), input.detectedAt());
        repository.save(assessment);
        publisher.publish(assessment);

        return assessment;
    }
}
