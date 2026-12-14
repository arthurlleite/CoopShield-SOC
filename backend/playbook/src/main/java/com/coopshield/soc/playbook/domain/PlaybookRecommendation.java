package com.coopshield.soc.playbook.domain;

import java.util.List;
import java.util.Objects;

/**
 * Um playbook recomendado para um conjunto de regras acionadas, com a
 * justificativa explicita da recomendacao (RNF-03): quais regras do
 * incidente ele cobre e quantos alertas ja o indicavam na propria regra
 * de deteccao ({@code recommendedPlaybook}).
 */
public record PlaybookRecommendation(
        Playbook playbook,
        List<String> matchedRuleIds,
        int hintCount,
        String rationale
) {

    public PlaybookRecommendation {
        Objects.requireNonNull(playbook, "playbook must not be null");
        Objects.requireNonNull(matchedRuleIds, "matchedRuleIds must not be null");
        Objects.requireNonNull(rationale, "rationale must not be null");
        if (hintCount < 0) {
            throw new IllegalArgumentException("hintCount must not be negative");
        }
        matchedRuleIds = List.copyOf(matchedRuleIds);
    }
}
