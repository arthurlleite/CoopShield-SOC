package com.coopshield.soc.incident.infrastructure.web;

import com.coopshield.soc.incident.domain.Evidence;
import com.coopshield.soc.incident.domain.Incident;
import com.coopshield.soc.incident.domain.IncidentStatus;
import com.coopshield.soc.incident.domain.PlaybookExecution;
import com.coopshield.soc.incident.domain.TimelineEntry;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Representacao completa de um incidente na API (Incident Workspace). */
public record IncidentResponse(
        String incidentId, String title, String severity, String status, String classification,
        String resolutionSummary, List<String> alertIds, List<String> ruleIds, List<String> affectedUserIds,
        List<String> correlationIds, String assignee, String recommendedPlaybookId, List<EvidenceResponse> evidence,
        List<TimelineEntryResponse> timeline, List<PlaybookExecutionResponse> playbookExecutions, String createdBy,
        Instant createdAt, Instant updatedAt, Instant containedAt, Instant closedAt, List<String> allowedTransitions
) {

    public static IncidentResponse from(Incident incident) {
        return new IncidentResponse(incident.incidentId().toString(), incident.title(), incident.severity().name(),
                incident.status().name(),
                incident.classification() == null ? null : incident.classification().name(),
                incident.resolutionSummary(), incident.alertIds().stream().map(UUID::toString).toList(),
                incident.ruleIds(), incident.affectedUserIds(), incident.correlationIds(), incident.assignee(),
                incident.recommendedPlaybookId(), incident.evidence().stream().map(EvidenceResponse::from).toList(),
                incident.timeline().stream().map(TimelineEntryResponse::from).toList(),
                incident.playbookExecutions().stream().map(PlaybookExecutionResponse::from).toList(),
                incident.createdBy(), incident.createdAt(), incident.updatedAt(), incident.containedAt(),
                incident.closedAt(), incident.status().allowedTargets().stream().map(IncidentStatus::name).toList());
    }

    public record EvidenceResponse(String evidenceId, String type, String reference, String description,
                                   String addedBy, Instant addedAt) {

        static EvidenceResponse from(Evidence e) {
            return new EvidenceResponse(e.evidenceId().toString(), e.type().name(), e.reference(), e.description(),
                    e.addedBy(), e.addedAt());
        }
    }

    public record TimelineEntryResponse(String entryId, String type, String actor, Instant at, String message) {

        static TimelineEntryResponse from(TimelineEntry t) {
            return new TimelineEntryResponse(t.entryId().toString(), t.type().name(), t.actor(), t.at(), t.message());
        }
    }

    public record PlaybookExecutionResponse(String executionId, String playbookId, String stepId, String stepTitle,
                                            String phase, String actionType, boolean automated, boolean simulated,
                                            String outcome, String executedBy, Instant executedAt) {

        static PlaybookExecutionResponse from(PlaybookExecution e) {
            return new PlaybookExecutionResponse(e.executionId().toString(), e.playbookId(), e.stepId(),
                    e.stepTitle(), e.phase(), e.actionType(), e.automated(), e.simulated(), e.outcome(),
                    e.executedBy(), e.executedAt());
        }
    }
}
