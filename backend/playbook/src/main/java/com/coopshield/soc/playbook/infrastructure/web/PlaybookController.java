package com.coopshield.soc.playbook.infrastructure.web;

import com.coopshield.soc.playbook.application.PlaybookCatalog;
import com.coopshield.soc.playbook.application.PlaybookNotFoundException;
import com.coopshield.soc.playbook.domain.PlaybookRecommendation;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Catalogo de playbooks defensivos simulados (RF-15), restrito aos perfis do
 * SOC - ver docs/architecture/roles-permissions.md. A execucao de um passo e
 * sempre feita no contexto de um incidente (modulo {@code incident}).
 */
@RestController
@RequestMapping("/api/v1/soc/playbooks")
@PreAuthorize("hasAnyRole('SOC_ANALYST', 'SOC_MANAGER')")
public class PlaybookController {

    private final PlaybookCatalog catalog;

    public PlaybookController(PlaybookCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    public List<PlaybookResponse> playbooks() {
        return catalog.findAll().stream().map(PlaybookResponse::from).toList();
    }

    /** Recomendacao por regras acionadas, ex.: {@code ?ruleId=RULE-001&ruleId=RULE-003}. */
    @GetMapping("/recommendations")
    public List<PlaybookRecommendationResponse> recommendations(
            @RequestParam(name = "ruleId", required = false) List<String> ruleIds) {
        List<PlaybookRecommendation> recommendations =
                catalog.recommend(ruleIds == null ? List.of() : ruleIds, List.of());
        return IntStream.range(0, recommendations.size())
                .mapToObj(index -> PlaybookRecommendationResponse.from(index + 1, recommendations.get(index)))
                .toList();
    }

    @GetMapping("/{playbookId}")
    public PlaybookResponse playbook(@PathVariable String playbookId) {
        return catalog.findById(playbookId)
                .map(PlaybookResponse::from)
                .orElseThrow(() -> new PlaybookNotFoundException(playbookId));
    }

    @ExceptionHandler(PlaybookNotFoundException.class)
    public ResponseEntity<Void> handleNotFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
    }
}
