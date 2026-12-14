package com.coopshield.soc.risk.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Dados de uma correspondencia de regra (modulo {@code detection}, via
 * {@code security.detection-alerts}) necessarios para calcular sua pontuacao
 * de risco. Espelha o subconjunto relevante de {@code DetectionMatchMessage}
 * — nao compartilhado como tipo Java entre modulos, conforme o padrao ja
 * estabelecido (ver docs/adr/ADR-013-pipeline-ingestao-normalizacao.md).
 *
 * <p>{@code mitreTechnique} e {@code recommendedPlaybook} sao opcionais (podem
 * ser nulos): nao participam do calculo, apenas sao repassados ao alerta
 * (Fase 8) para explicabilidade - ver docs/adr/ADR-017-alertas-incidentes-playbooks.md.
 */
public record RiskInput(
        UUID matchId,
        String ruleId,
        String ruleName,
        String actorUserId,
        int observedValue,
        int threshold,
        List<String> evidenceEventIds,
        String severity,
        String mitreTactic,
        String mitreTechnique,
        String recommendedPlaybook,
        String correlationId,
        Instant detectedAt
) {

    public RiskInput {
        Objects.requireNonNull(matchId, "matchId must not be null");
        Objects.requireNonNull(ruleId, "ruleId must not be null");
        Objects.requireNonNull(ruleName, "ruleName must not be null");
        Objects.requireNonNull(actorUserId, "actorUserId must not be null");
        Objects.requireNonNull(evidenceEventIds, "evidenceEventIds must not be null");
        Objects.requireNonNull(severity, "severity must not be null");
        Objects.requireNonNull(mitreTactic, "mitreTactic must not be null");
        Objects.requireNonNull(correlationId, "correlationId must not be null");
        Objects.requireNonNull(detectedAt, "detectedAt must not be null");
        evidenceEventIds = List.copyOf(evidenceEventIds);
    }
}
