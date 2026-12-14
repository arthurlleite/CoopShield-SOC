package com.coopshield.soc.incident.application;

import java.util.Collection;
import java.util.List;

/**
 * Porta de saida para o modulo {@code playbook}: recomendacao por regras
 * acionadas (RF-15) e execucao simulada de um passo. O adaptador traduz
 * playbook/passo inexistente em {@link UnknownPlaybookStepException}.
 */
public interface PlaybookPort {

    List<RecommendedPlaybook> recommend(Collection<String> ruleIds, Collection<String> hintedPlaybookIds);

    SimulatedPlaybookStep simulate(String playbookId, String stepId);
}
