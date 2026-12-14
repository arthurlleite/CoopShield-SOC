package com.coopshield.soc.eventnormalization.application;

import com.coopshield.soc.dataprotection.application.EventDataProtection;
import com.coopshield.soc.dataprotection.application.ProtectedFields;
import com.coopshield.soc.dataprotection.domain.LogSafe;
import com.coopshield.soc.dataprotection.domain.SensitiveField;
import com.coopshield.soc.eventnormalization.domain.EventNormalizationException;
import com.coopshield.soc.sharedkernel.event.Actor;
import com.coopshield.soc.sharedkernel.event.DeviceContext;
import com.coopshield.soc.sharedkernel.event.EventEnvelope;
import com.coopshield.soc.sharedkernel.event.NetworkContext;
import com.coopshield.soc.sharedkernel.event.Outcome;
import com.coopshield.soc.sharedkernel.event.Target;
import com.coopshield.soc.sharedkernel.identifiers.CorrelationId;
import com.coopshield.soc.sharedkernel.identifiers.EventId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Transforma um evento bruto recebido de {@code security.raw-events} em um
 * {@link EventEnvelope} valido, persiste de forma idempotente e publica em
 * {@code security.normalized-events}.
 *
 * <p><b>Protecao de dados (Fase 9):</b> antes de construir o envelope, os
 * campos de texto livre do evento ({@code actor.userId}, {@code actor.unit},
 * {@code target.resourceId}, {@code device.deviceId} e todo
 * {@code metadata.*}) passam pela porta {@link EventDataProtection} do
 * modulo {@code dataprotection}, que classifica o evento e troca valores
 * sensiveis por tokens deterministicos. Assim {@code security_events} e
 * {@code security.normalized-events} so recebem tokens (RF-04/RF-05) e
 * {@code dataClassification} reflete o dado efetivamente encontrado - ver
 * docs/adr/ADR-018-protecao-de-dados-implementacao.md. O IP de origem
 * continua pseudonimizado por {@link IpHasher} (formato de
 * {@code networkContext.ipHash} inalterado desde a Fase 4).
 */
public class EventNormalizationService {

    private static final Logger log = LoggerFactory.getLogger(EventNormalizationService.class);

    static final String ACTOR_USER_ID = "actor.userId";
    static final String ACTOR_UNIT = "actor.unit";
    static final String TARGET_RESOURCE_ID = "target.resourceId";
    static final String DEVICE_ID = "device.deviceId";
    static final String METADATA_PREFIX = "metadata.";

    private final NormalizedEventRepository repository;
    private final NormalizedEventPublisher publisher;
    private final EventDataProtection dataProtection;

    public EventNormalizationService(NormalizedEventRepository repository, NormalizedEventPublisher publisher,
                                     EventDataProtection dataProtection) {
        this.repository = repository;
        this.publisher = publisher;
        this.dataProtection = Objects.requireNonNull(dataProtection, "dataProtection must not be null");
    }

    public void normalize(
            String eventId, String eventVersion, String eventType, Instant timestamp, String source,
            String actorUserId, String actorRole, String actorUnit, String targetResourceType,
            String targetResourceId, String action, String outcome, String deviceId, boolean deviceKnown,
            String sourceIp, String geo, String correlationId, Map<String, String> metadata
    ) {
        List<String> violations = new ArrayList<>();

        EventId parsedEventId = require(eventId, "eventId", violations, EventId::of);
        CorrelationId parsedCorrelationId = require(correlationId, "correlationId", violations, CorrelationId::of);
        Outcome parsedOutcome = require(outcome, "outcome", violations, value -> Outcome.valueOf(value.trim().toUpperCase()));
        requireBlank(eventType, "eventType", violations);
        requireBlank(source, "source", violations);
        requireBlank(actorUserId, "actor.userId", violations);
        requireBlank(actorRole, "actor.role", violations);
        requireBlank(targetResourceType, "target.resourceType", violations);
        requireBlank(targetResourceId, "target.resourceId", violations);
        requireBlank(action, "action", violations);
        requireBlank(deviceId, "device.deviceId", violations);
        requireBlank(sourceIp, "sourceIp", violations);
        if (timestamp == null) {
            violations.add("timestamp must not be null");
        }

        if (!violations.isEmpty()) {
            throw new EventNormalizationException(violations);
        }

        Map<String, String> safeMetadata = metadata == null ? Map.of() : metadata;
        ProtectedFields protectedFields = dataProtection.protect(
                fieldsToProtect(actorUserId, actorUnit, targetResourceId, deviceId, safeMetadata));

        EventEnvelope envelope = new EventEnvelope(
                parsedEventId,
                eventVersion == null || eventVersion.isBlank() ? "1.0" : eventVersion,
                eventType,
                timestamp,
                source,
                new Actor(protectedFields.get(ACTOR_USER_ID), actorRole, protectedFields.get(ACTOR_UNIT)),
                new Target(targetResourceType, protectedFields.get(TARGET_RESOURCE_ID)),
                action,
                parsedOutcome,
                new DeviceContext(protectedFields.get(DEVICE_ID), deviceKnown),
                new NetworkContext(IpHasher.hash(sourceIp), geo == null || geo.isBlank() ? "unknown" : geo),
                protectedFields.classification(),
                parsedCorrelationId,
                protectedMetadata(safeMetadata, protectedFields));

        if (!protectedFields.sensitiveFields().isEmpty() && log.isDebugEnabled()) {
            log.debug("Event {} classified {} with tokenized fields {}", parsedEventId,
                    protectedFields.classification(),
                    protectedFields.sensitiveFields().stream().map(SensitiveField::path).toList());
        }

        boolean newlyPersisted = repository.saveIfAbsent(envelope);
        if (newlyPersisted) {
            publisher.publish(envelope);
        }
    }

    private static Map<String, String> fieldsToProtect(String actorUserId, String actorUnit, String targetResourceId,
                                                       String deviceId, Map<String, String> metadata) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put(ACTOR_USER_ID, actorUserId);
        if (actorUnit != null) {
            fields.put(ACTOR_UNIT, actorUnit);
        }
        fields.put(TARGET_RESOURCE_ID, targetResourceId);
        fields.put(DEVICE_ID, deviceId);
        metadata.forEach((key, value) -> fields.put(METADATA_PREFIX + key, value));
        return fields;
    }

    private static Map<String, String> protectedMetadata(Map<String, String> metadata, ProtectedFields protectedFields) {
        Map<String, String> result = new LinkedHashMap<>();
        metadata.forEach((key, value) -> {
            if (key != null && value != null) {
                result.put(key, protectedFields.get(METADATA_PREFIX + key));
            }
        });
        return result;
    }

    private void requireBlank(String value, String fieldName, List<String> violations) {
        if (value == null || value.isBlank()) {
            violations.add(fieldName + " must not be blank");
        }
    }

    private <T> T require(String value, String fieldName, List<String> violations, java.util.function.Function<String, T> parser) {
        if (value == null || value.isBlank()) {
            violations.add(fieldName + " must not be blank");
            return null;
        }
        try {
            return parser.apply(value);
        } catch (IllegalArgumentException e) {
            // A mensagem de violacao vai para log e dead-letter: valor redigido (RNF-02).
            violations.add(fieldName + " is invalid: '" + LogSafe.redact(value) + "'");
            return null;
        }
    }
}
