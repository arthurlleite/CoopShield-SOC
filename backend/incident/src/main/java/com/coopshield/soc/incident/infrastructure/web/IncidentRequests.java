package com.coopshield.soc.incident.infrastructure.web;

import com.coopshield.soc.incident.domain.EvidenceType;
import com.coopshield.soc.incident.domain.IncidentClassification;
import com.coopshield.soc.incident.domain.IncidentStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

/** Corpos de requisicao da API de incidentes, com validacao de borda (bean validation). */
public final class IncidentRequests {

    static final String USERNAME_PATTERN = "[A-Za-z0-9._-]{3,64}";

    private IncidentRequests() {
    }

    /** Promocao de alertas (RF-12). {@code title} e {@code assignee} sao opcionais. */
    public record CreateIncidentRequest(
            @NotEmpty @Size(max = 50) List<@NotNull UUID> alertIds,
            @Size(max = 200) String title,
            @Pattern(regexp = USERNAME_PATTERN) String assignee
    ) {
    }

    /**
     * Transicao de status. Para {@code CLOSED}, {@code classification} e
     * {@code resolutionSummary} sao obrigatorios.
     */
    public record IncidentTransitionRequest(
            @NotNull IncidentStatus targetStatus,
            @Size(max = 1000) String reason,
            IncidentClassification classification,
            @Size(max = 4000) String resolutionSummary
    ) {
    }

    public record IncidentAssignmentRequest(@NotBlank @Pattern(regexp = USERNAME_PATTERN) String assignee) {
    }

    public record NoteRequest(@NotBlank @Size(max = 4000) String text) {
    }

    /** {@code type} aceita SECURITY_EVENT ou ANALYST_ARTIFACT (ALERT so por promocao). */
    public record EvidenceRequest(
            @NotNull EvidenceType type,
            @NotBlank @Size(max = 200) String reference,
            @NotBlank @Size(max = 1000) String description
    ) {
    }

    public record PlaybookExecutionRequest(
            @NotBlank @Size(max = 100) String playbookId,
            @NotBlank @Size(max = 100) String stepId
    ) {
    }
}
