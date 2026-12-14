package com.coopshield.soc.incident.infrastructure.playbook;

import com.coopshield.soc.incident.application.PlaybookPort;
import com.coopshield.soc.incident.application.RecommendedPlaybook;
import com.coopshield.soc.incident.application.SimulatedPlaybookStep;
import com.coopshield.soc.incident.application.UnknownPlaybookStepException;
import com.coopshield.soc.playbook.application.PlaybookCatalog;
import com.coopshield.soc.playbook.application.PlaybookNotFoundException;
import com.coopshield.soc.playbook.domain.Playbook;
import com.coopshield.soc.playbook.domain.PlaybookRecommendation;
import com.coopshield.soc.playbook.domain.SimulatedStepResult;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.stream.IntStream;

/** Adapta o catalogo do modulo {@code playbook} a porta {@link PlaybookPort}. */
@Component
public class CatalogPlaybookAdapter implements PlaybookPort {

    private final PlaybookCatalog catalog;

    public CatalogPlaybookAdapter(PlaybookCatalog catalog) {
        this.catalog = catalog;
    }

    @Override
    public List<RecommendedPlaybook> recommend(Collection<String> ruleIds, Collection<String> hintedPlaybookIds) {
        List<PlaybookRecommendation> recommendations = catalog.recommend(ruleIds, hintedPlaybookIds);
        return IntStream.range(0, recommendations.size())
                .mapToObj(index -> toRecommended(index + 1, recommendations.get(index)))
                .toList();
    }

    @Override
    public SimulatedPlaybookStep simulate(String playbookId, String stepId) {
        try {
            SimulatedStepResult result = catalog.simulateStep(playbookId, stepId);
            return new SimulatedPlaybookStep(result.playbookId(), result.playbookName(), result.stepId(),
                    result.stepTitle(), result.phase().name(), result.actionType().name(), result.automated(),
                    result.outcome());
        } catch (PlaybookNotFoundException e) {
            throw new UnknownPlaybookStepException(playbookId + "/" + stepId);
        }
    }

    private static RecommendedPlaybook toRecommended(int rank, PlaybookRecommendation recommendation) {
        Playbook playbook = recommendation.playbook();
        List<RecommendedPlaybook.Step> steps = playbook.steps().stream()
                .map(step -> new RecommendedPlaybook.Step(step.id(), step.order(), step.phase().name(),
                        step.actionType().name(), step.automated(), step.title(), step.description()))
                .toList();
        return new RecommendedPlaybook(rank, playbook.id(), playbook.name(), playbook.description(),
                playbook.mitreTechniques(), recommendation.matchedRuleIds(), recommendation.hintCount(),
                recommendation.rationale(), steps);
    }
}
