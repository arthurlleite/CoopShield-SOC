package com.coopshield.soc.incident.infrastructure.web;

import com.coopshield.soc.incident.application.IncidentNotFoundException;
import com.coopshield.soc.incident.application.IncidentService;
import com.coopshield.soc.incident.domain.Incident;
import com.coopshield.soc.incident.domain.IncidentSeverity;
import com.coopshield.soc.incident.domain.IncidentStatus;
import com.coopshield.soc.incident.infrastructure.web.IncidentRequests.CreateIncidentRequest;
import com.coopshield.soc.incident.infrastructure.web.IncidentRequests.EvidenceRequest;
import com.coopshield.soc.incident.infrastructure.web.IncidentRequests.IncidentAssignmentRequest;
import com.coopshield.soc.incident.infrastructure.web.IncidentRequests.IncidentTransitionRequest;
import com.coopshield.soc.incident.infrastructure.web.IncidentRequests.NoteRequest;
import com.coopshield.soc.incident.infrastructure.web.IncidentRequests.PlaybookExecutionRequest;
import com.coopshield.soc.sharedkernel.identity.AuthenticatedPrincipal;
import com.coopshield.soc.sharedkernel.identity.Role;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
 * Incident Workspace (UC-10 a UC-13). O ator registrado e sempre o usuario
 * autenticado; encerrar incidente CRITICAL exige SOC_MANAGER (verificado no
 * servico, que tambem audita a negativa).
 */
@RestController
@RequestMapping("/api/v1/soc/incidents")
@PreAuthorize("hasAnyRole('SOC_ANALYST', 'SOC_MANAGER')")
public class IncidentController {

    private static final UUID MALFORMED = new UUID(0L, 0L);

    private final IncidentService service;

    public IncidentController(IncidentService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<IncidentResponse> create(@Valid @RequestBody CreateIncidentRequest request,
                                                   @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        Incident incident = service.create(request.alertIds(), request.title(), request.assignee(),
                principal.username());
        return ResponseEntity.status(HttpStatus.CREATED).body(IncidentResponse.from(incident));
    }

    @GetMapping
    public List<IncidentResponse> incidents(@RequestParam(required = false) IncidentStatus status,
                                            @RequestParam(required = false) IncidentSeverity severity,
                                            @RequestParam(defaultValue = "100") int limit) {
        return service.search(status, severity, limit).stream().map(IncidentResponse::from).toList();
    }

    @GetMapping("/{incidentId}")
    public IncidentResponse incident(@PathVariable String incidentId) {
        UUID id = parse(incidentId);
        return service.find(id).map(IncidentResponse::from).orElseThrow(() -> new IncidentNotFoundException(id));
    }

    @PostMapping("/{incidentId}/transitions")
    public IncidentResponse transition(@PathVariable String incidentId,
                                       @Valid @RequestBody IncidentTransitionRequest request,
                                       @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return IncidentResponse.from(service.transition(parse(incidentId), request.targetStatus(), request.reason(),
                request.classification(), request.resolutionSummary(), principal.username(),
                principal.role() == Role.SOC_MANAGER));
    }

    @PutMapping("/{incidentId}/assignee")
    public IncidentResponse assign(@PathVariable String incidentId,
                                   @Valid @RequestBody IncidentAssignmentRequest request,
                                   @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return IncidentResponse.from(service.assign(parse(incidentId), request.assignee(), principal.username()));
    }

    @PostMapping("/{incidentId}/notes")
    public ResponseEntity<IncidentResponse> addNote(@PathVariable String incidentId,
                                                    @Valid @RequestBody NoteRequest request,
                                                    @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(IncidentResponse.from(
                service.addNote(parse(incidentId), request.text(), principal.username())));
    }

    @PostMapping("/{incidentId}/evidence")
    public ResponseEntity<IncidentResponse> addEvidence(@PathVariable String incidentId,
                                                        @Valid @RequestBody EvidenceRequest request,
                                                        @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(IncidentResponse.from(service.addEvidence(
                parse(incidentId), request.type(), request.reference(), request.description(), principal.username())));
    }

    @GetMapping("/{incidentId}/playbook-recommendations")
    public List<IncidentPlaybookRecommendationResponse> recommendations(@PathVariable String incidentId) {
        UUID id = parse(incidentId);
        Incident incident = service.find(id).orElseThrow(() -> new IncidentNotFoundException(id));
        return service.recommendations(id).stream()
                .map(playbook -> IncidentPlaybookRecommendationResponse.from(playbook, incident))
                .toList();
    }

    /** Executa um passo de playbook de forma SIMULADA (nenhuma acao real). */
    @PostMapping("/{incidentId}/playbook-executions")
    public ResponseEntity<IncidentResponse> executePlaybookStep(
            @PathVariable String incidentId, @Valid @RequestBody PlaybookExecutionRequest request,
            @AuthenticationPrincipal AuthenticatedPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(IncidentResponse.from(service.executePlaybookStep(
                parse(incidentId), request.playbookId(), request.stepId(), principal.username())));
    }

    /** Identificador mal formado e tratado como inexistente (404), como em {@code RiskController}. */
    private static UUID parse(String incidentId) {
        try {
            return UUID.fromString(incidentId);
        } catch (IllegalArgumentException malformed) {
            throw new IncidentNotFoundException(MALFORMED);
        }
    }
}
