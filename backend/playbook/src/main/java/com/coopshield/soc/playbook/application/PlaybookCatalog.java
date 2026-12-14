package com.coopshield.soc.playbook.application;

import com.coopshield.soc.playbook.domain.Playbook;
import com.coopshield.soc.playbook.domain.PlaybookRecommendation;
import com.coopshield.soc.playbook.domain.PlaybookRecommender;
import com.coopshield.soc.playbook.domain.PlaybookStep;
import com.coopshield.soc.playbook.domain.SimulatedStepResult;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Casos de uso do catalogo de playbooks: consulta, recomendacao (RF-15) e
 * execucao simulada de um passo. O catalogo e imutavel durante a vida do
 * processo - os playbooks sao versionados em YAML junto ao codigo, como as
 * regras de deteccao (ver docs/adr/ADR-017-alertas-incidentes-playbooks.md).
 */
public class PlaybookCatalog {

    private final List<Playbook> playbooks;
    private final PlaybookRecommender recommender;

    public PlaybookCatalog(List<Playbook> playbooks, PlaybookRecommender recommender) {
        Set<String> ids = new HashSet<>();
        for (Playbook playbook : playbooks) {
            if (!ids.add(playbook.id())) {
                throw new IllegalStateException("Duplicate playbook id in catalog: " + playbook.id());
            }
        }
        this.playbooks = playbooks.stream().sorted(Comparator.comparing(Playbook::id)).toList();
        this.recommender = recommender;
    }

    public List<Playbook> findAll() {
        return playbooks;
    }

    public Optional<Playbook> findById(String playbookId) {
        return playbooks.stream().filter(playbook -> playbook.id().equals(playbookId)).findFirst();
    }

    public List<PlaybookRecommendation> recommend(Collection<String> ruleIds, Collection<String> hintedPlaybookIds) {
        return recommender.recommend(playbooks, ruleIds, hintedPlaybookIds);
    }

    /**
     * Executa (de forma simulada) um passo de um playbook. Nada real
     * acontece: o resultado descreve o efeito que a acao teria, para ser
     * registrado pelo chamador (linha do tempo do incidente e auditoria).
     */
    public SimulatedStepResult simulateStep(String playbookId, String stepId) {
        Playbook playbook = findById(playbookId).orElseThrow(() -> new PlaybookNotFoundException(playbookId));
        PlaybookStep step = playbook.step(stepId)
                .orElseThrow(() -> new PlaybookNotFoundException(playbookId + "/" + stepId));
        return SimulatedStepResult.of(playbook, step);
    }
}
