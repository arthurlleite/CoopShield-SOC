package com.coopshield.soc.incident.infrastructure.mongo;

import com.coopshield.soc.incident.domain.Incident;
import com.coopshield.soc.incident.domain.IncidentClassification;
import com.coopshield.soc.incident.domain.IncidentSeverity;
import com.coopshield.soc.incident.domain.IncidentStatus;
import com.coopshield.soc.incident.infrastructure.mongo.EmbeddedDocuments.EvidenceDocument;
import com.coopshield.soc.incident.infrastructure.mongo.EmbeddedDocuments.PlaybookExecutionDocument;
import com.coopshield.soc.incident.infrastructure.mongo.EmbeddedDocuments.TimelineEntryDocument;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Modelo de persistencia da colecao {@code incidents}. Indices criados por
 * {@link IncidentMongoIndexes}; {@code version} e o controle de concorrencia
 * otimista.
 */
@Document(collection = "incidents")
public class IncidentDocument {

    @Id
    private String incidentId;

    private String title;
    private String severity;
    private String status;
    private String classification;
    private String resolutionSummary;
    private List<String> alertIds;
    private List<String> ruleIds;
    private List<String> affectedUserIds;
    private List<String> correlationIds;
    private String assignee;
    private String recommendedPlaybookId;
    private List<EvidenceDocument> evidence;
    private List<TimelineEntryDocument> timeline;
    private List<PlaybookExecutionDocument> playbookExecutions;
    private String createdBy;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant containedAt;
    private Instant closedAt;

    @Version
    private Long version;

    protected IncidentDocument() {
        // Construtor exigido pelo Spring Data para materializacao via reflexao.
    }

    public static IncidentDocument fromDomain(Incident incident) {
        IncidentDocument d = new IncidentDocument();
        d.incidentId = incident.incidentId().toString();
        d.title = incident.title();
        d.severity = incident.severity().name();
        d.status = incident.status().name();
        d.classification = incident.classification() == null ? null : incident.classification().name();
        d.resolutionSummary = incident.resolutionSummary();
        d.alertIds = incident.alertIds().stream().map(UUID::toString).toList();
        d.ruleIds = incident.ruleIds();
        d.affectedUserIds = incident.affectedUserIds();
        d.correlationIds = incident.correlationIds();
        d.assignee = incident.assignee();
        d.recommendedPlaybookId = incident.recommendedPlaybookId();
        d.evidence = incident.evidence().stream().map(EvidenceDocument::fromDomain).toList();
        d.timeline = incident.timeline().stream().map(TimelineEntryDocument::fromDomain).toList();
        d.playbookExecutions = incident.playbookExecutions().stream()
                .map(PlaybookExecutionDocument::fromDomain).toList();
        d.createdBy = incident.createdBy();
        d.createdAt = incident.createdAt();
        d.updatedAt = incident.updatedAt();
        d.containedAt = incident.containedAt();
        d.closedAt = incident.closedAt();
        d.version = incident.version();
        return d;
    }

    public Incident toDomain() {
        return new Incident(UUID.fromString(incidentId), title, IncidentSeverity.valueOf(severity),
                IncidentStatus.valueOf(status),
                classification == null ? null : IncidentClassification.valueOf(classification), resolutionSummary,
                alertIds.stream().map(UUID::fromString).toList(), orEmpty(ruleIds), orEmpty(affectedUserIds),
                orEmpty(correlationIds), assignee, recommendedPlaybookId,
                orEmpty(evidence).stream().map(EvidenceDocument::toDomain).toList(),
                orEmpty(timeline).stream().map(TimelineEntryDocument::toDomain).toList(),
                orEmpty(playbookExecutions).stream().map(PlaybookExecutionDocument::toDomain).toList(),
                createdBy, createdAt, updatedAt, containedAt, closedAt, version);
    }

    private static <T> List<T> orEmpty(List<T> values) {
        return values == null ? List.of() : values;
    }
}
