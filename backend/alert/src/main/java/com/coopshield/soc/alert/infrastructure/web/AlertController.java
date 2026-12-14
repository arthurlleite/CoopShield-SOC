package com.coopshield.soc.alert.infrastructure.web;

import com.coopshield.soc.alert.application.AlertNotFoundException;
import com.coopshield.soc.alert.application.AlertService;
import com.coopshield.soc.alert.domain.AlertSeverity;
import com.coopshield.soc.alert.domain.AlertStatus;
import com.coopshield.soc.sharedkernel.identity.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Alert Center (UC-08, UC-09): listagem filtrada, detalhe, transicoes de
 * estado e atribuicao. O ator registrado no historico e na auditoria e
 * sempre o usuario autenticado - nunca um valor enviado pelo cliente.
 */
@RestController
@RequestMapping("/api/v1/soc/alerts")
@PreAuthorize("hasAnyRole('SOC_ANALYST', 'SOC_MANAGER')")
public class AlertController {

    private final AlertService alertService;

    public AlertController(AlertService alertService) {
        this.alertService = alertService;
    }

    @GetMapping
    public List<AlertResponse> alerts(@RequestParam(required = false) AlertStatus status,
                                      @RequestParam(required = false) AlertSeverity severity,
                                      @RequestParam(defaultValue = "100") int limit) {
        return alertService.search(status, severity, limit).stream().map(AlertResponse::from).toList();
    }

    @GetMapping("/{alertId}")
    public AlertResponse alert(@PathVariable String alertId) {
        UUID id = AlertIds.parse(alertId);
        return alertService.find(id).map(AlertResponse::from).orElseThrow(() -> new AlertNotFoundException(id));
    }

    @PostMapping("/{alertId}/transitions")
    public AlertResponse transition(@PathVariable String alertId, @Valid @RequestBody AlertTransitionRequest request,
                                    @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return AlertResponse.from(alertService.transition(
                AlertIds.parse(alertId), request.targetStatus(), request.reason(), principal.username()));
    }

    @PutMapping("/{alertId}/assignee")
    public AlertResponse assign(@PathVariable String alertId, @Valid @RequestBody AlertAssignmentRequest request,
                                @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return AlertResponse.from(alertService.assign(AlertIds.parse(alertId), request.assignee(),
                principal.username()));
    }
}
