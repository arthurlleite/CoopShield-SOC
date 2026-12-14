package com.coopshield.soc.playbook.domain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * Recomendacao deterministica de playbooks (RF-15). Para um conjunto de
 * regras acionadas e de indicacoes vindas das proprias regras de deteccao
 * ({@code recommendedPlaybook} de cada alerta), retorna os playbooks que
 * cobrem ao menos uma regra ou foram indicados ao menos uma vez, ordenados
 * por:
 * <ol>
 *   <li>quantidade de regras do incidente cobertas (decrescente);</li>
 *   <li>quantidade de indicacoes das regras de deteccao (decrescente);</li>
 *   <li>identificador do playbook (crescente), apenas para desempate estavel.</li>
 * </ol>
 * Puro: sem estado, sem relogio, sem I/O.
 */
public final class PlaybookRecommender {

    public List<PlaybookRecommendation> recommend(Collection<Playbook> catalog, Collection<String> ruleIds,
                                                  Collection<String> hintedPlaybookIds) {
        List<String> distinctRuleIds = ruleIds.stream().distinct().sorted().toList();
        List<PlaybookRecommendation> recommendations = new ArrayList<>();
        for (Playbook playbook : catalog) {
            List<String> matched = distinctRuleIds.stream()
                    .filter(playbook.applicableRuleIds()::contains)
                    .toList();
            int hints = (int) hintedPlaybookIds.stream().filter(playbook.id()::equals).count();
            if (matched.isEmpty() && hints == 0) {
                continue;
            }
            recommendations.add(new PlaybookRecommendation(playbook, matched, hints, rationale(matched, hints)));
        }
        recommendations.sort(Comparator
                .comparingInt((PlaybookRecommendation r) -> r.matchedRuleIds().size()).reversed()
                .thenComparing(Comparator.comparingInt(PlaybookRecommendation::hintCount).reversed())
                .thenComparing(r -> r.playbook().id()));
        return List.copyOf(recommendations);
    }

    private static String rationale(List<String> matched, int hints) {
        String coverage = matched.isEmpty()
                ? "Nao cobre diretamente as regras acionadas"
                : "Cobre " + matched.size() + " regra(s) acionada(s): " + String.join(", ", matched);
        String hinted = hints == 0
                ? "nenhuma regra de deteccao o indica como playbook padrao"
                : "indicado como playbook padrao por " + hints + " alerta(s)";
        return coverage + "; " + hinted + ".";
    }
}
