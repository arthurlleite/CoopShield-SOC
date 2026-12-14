package com.coopshield.soc.risk.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Calculo deterministico e explicavel da pontuacao de risco final (0-100) de
 * uma correspondencia de regra, a partir de quatro fatores independentes —
 * ver docs/adr/ADR-015-motor-de-risco.md para a justificativa completa dos
 * pesos abaixo. Puro: nao acessa banco, Kafka ou relogio de parede alem de
 * {@code Instant.now()} para o timestamp da propria avaliacao (mesmo padrao
 * de {@code RuleEvaluator} em {@code detection}).
 */
public final class RiskScoreCalculator {

    private static final Map<String, Integer> SEVERITY_POINTS = Map.of(
            "LOW", 10,
            "MEDIUM", 25,
            "HIGH", 45,
            "CRITICAL", 70);

    private static final Map<String, Integer> MITRE_TACTIC_POINTS = Map.of(
            "Exfiltration", 15,
            "Privilege Escalation", 15,
            "Credential Access", 12,
            "Persistence", 10,
            "Initial Access", 8,
            "Collection", 8,
            "Discovery", 5);

    private static final int DEFAULT_MITRE_TACTIC_POINTS = 5;
    private static final int MAX_VOLUME_BONUS = 15;
    private static final int VOLUME_POINTS_PER_UNIT = 3;
    private static final int MAX_RECURRENCE_BONUS = 15;
    private static final int RECURRENCE_POINTS_PER_PRIOR_MATCH = 5;
    private static final int MIN_SCORE = 0;
    private static final int MAX_SCORE = 100;

    public RiskAssessment calculate(RiskInput input, int priorMatchCountForActor) {
        List<RiskFactor> factors = new ArrayList<>();
        factors.add(severityFactor(input.severity()));
        factors.add(mitreTacticFactor(input.mitreTactic()));
        factors.add(volumeExceedanceFactor(input.observedValue(), input.threshold()));
        factors.add(actorRecurrenceFactor(priorMatchCountForActor));

        int rawScore = factors.stream().mapToInt(RiskFactor::points).sum();
        int clampedScore = Math.max(MIN_SCORE, Math.min(MAX_SCORE, rawScore));

        return new RiskAssessment(
                UUID.randomUUID(), input.matchId(), input.ruleId(), input.ruleName(), input.actorUserId(),
                input.correlationId(), input.severity(), input.mitreTactic(), input.mitreTechnique(),
                input.recommendedPlaybook(), clampedScore, factors, input.evidenceEventIds(), input.detectedAt(),
                Instant.now());
    }

    private RiskFactor severityFactor(String severity) {
        int points = SEVERITY_POINTS.getOrDefault(severity, 0);
        return new RiskFactor("SEVERITY", points,
                "Severidade da regra acionada: " + severity + " (+" + points + ")");
    }

    private RiskFactor mitreTacticFactor(String mitreTactic) {
        int points = MITRE_TACTIC_POINTS.getOrDefault(mitreTactic, DEFAULT_MITRE_TACTIC_POINTS);
        return new RiskFactor("MITRE_TACTIC", points,
                "Tatica MITRE ATT&CK mapeada: " + mitreTactic + " (+" + points + ")");
    }

    private RiskFactor volumeExceedanceFactor(int observedValue, int threshold) {
        int excess = observedValue - threshold;
        if (threshold <= 0 || excess <= 0) {
            return new RiskFactor("VOLUME_EXCEEDANCE", 0,
                    "Valor observado (" + observedValue + ") nao excedeu o limite (" + threshold + ")");
        }
        int points = Math.min(MAX_VOLUME_BONUS, excess * VOLUME_POINTS_PER_UNIT);
        return new RiskFactor("VOLUME_EXCEEDANCE", points,
                "Valor observado (" + observedValue + ") excedeu o limite (" + threshold + ") em " + excess
                        + " (+" + points + ", limite de " + MAX_VOLUME_BONUS + ")");
    }

    private RiskFactor actorRecurrenceFactor(int priorMatchCountForActor) {
        if (priorMatchCountForActor <= 0) {
            return new RiskFactor("ACTOR_RECURRENCE", 0,
                    "Nenhuma outra correspondencia deste ator nas ultimas 24h");
        }
        int points = Math.min(MAX_RECURRENCE_BONUS, priorMatchCountForActor * RECURRENCE_POINTS_PER_PRIOR_MATCH);
        return new RiskFactor("ACTOR_RECURRENCE", points,
                priorMatchCountForActor + " outra(s) correspondencia(s) deste ator nas ultimas 24h (+" + points
                        + ", limite de " + MAX_RECURRENCE_BONUS + ")");
    }
}
