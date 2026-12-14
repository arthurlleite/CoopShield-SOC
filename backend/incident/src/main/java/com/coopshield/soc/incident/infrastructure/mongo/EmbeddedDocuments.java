package com.coopshield.soc.incident.infrastructure.mongo;

import com.coopshield.soc.incident.domain.Evidence;
import com.coopshield.soc.incident.domain.EvidenceType;
import com.coopshield.soc.incident.domain.PlaybookExecution;
import com.coopshield.soc.incident.domain.TimelineEntry;
import com.coopshield.soc.incident.domain.TimelineEntryType;

import java.time.Instant;
import java.util.UUID;

/**
 * Subdocumentos embutidos em {@code incidents}: linha do tempo, evidencias e
 * execucoes de playbook ficam no proprio documento do incidente (leitura em
 * uma unica consulta, sem colecao {@code investigation_notes} separada - ver
 * docs/adr/ADR-017-alertas-incidentes-playbooks.md).
 */
final class EmbeddedDocuments {

    private EmbeddedDocuments() {
    }

    record TimelineEntryDocument(String entryId, String type, String actor, Instant at, String message) {

        static TimelineEntryDocument fromDomain(TimelineEntry entry) {
            return new TimelineEntryDocument(entry.entryId().toString(), entry.type().name(), entry.actor(),
                    entry.at(), entry.message());
        }

        TimelineEntry toDomain() {
            return new TimelineEntry(UUID.fromString(entryId), TimelineEntryType.valueOf(type), actor, at, message);
        }
    }

    record EvidenceDocument(String evidenceId, String type, String reference, String description, String addedBy,
                            Instant addedAt) {

        static EvidenceDocument fromDomain(Evidence evidence) {
            return new EvidenceDocument(evidence.evidenceId().toString(), evidence.type().name(),
                    evidence.reference(), evidence.description(), evidence.addedBy(), evidence.addedAt());
        }

        Evidence toDomain() {
            return new Evidence(UUID.fromString(evidenceId), EvidenceType.valueOf(type), reference, description,
                    addedBy, addedAt);
        }
    }

    record PlaybookExecutionDocument(String executionId, String playbookId, String stepId, String stepTitle,
                                     String phase, String actionType, boolean automated, boolean simulated,
                                     String outcome, String executedBy, Instant executedAt) {

        static PlaybookExecutionDocument fromDomain(PlaybookExecution execution) {
            return new PlaybookExecutionDocument(execution.executionId().toString(), execution.playbookId(),
                    execution.stepId(), execution.stepTitle(), execution.phase(), execution.actionType(),
                    execution.automated(), execution.simulated(), execution.outcome(), execution.executedBy(),
                    execution.executedAt());
        }

        PlaybookExecution toDomain() {
            return new PlaybookExecution(UUID.fromString(executionId), playbookId, stepId, stepTitle, phase,
                    actionType, automated, simulated, outcome, executedBy, executedAt);
        }
    }
}
