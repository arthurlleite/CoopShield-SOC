package com.coopshield.soc.dataprotection.application;

import com.coopshield.soc.audit.application.AuditPort;
import com.coopshield.soc.audit.domain.AuditEvent;
import com.coopshield.soc.audit.domain.AuditEventType;
import com.coopshield.soc.dataprotection.domain.DataMasker;
import com.coopshield.soc.dataprotection.domain.DetokenizationDenialReason;
import com.coopshield.soc.dataprotection.domain.DetokenizationOutcome;
import com.coopshield.soc.dataprotection.domain.DetokenizationPolicy;
import com.coopshield.soc.dataprotection.domain.LogSafe;
import com.coopshield.soc.dataprotection.domain.SensitiveDataType;
import com.coopshield.soc.dataprotection.domain.TokenFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Destokenizacao controlada (RF-07, RF-19): perfil autorizado, justificativa
 * obrigatoria, limite por ator e auditoria de toda tentativa - concedida ou
 * negada - com ator, perfil, token, justificativa (redigida) e resultado.
 * O valor em claro so existe no {@link DetokenizationResult} devolvido ao
 * chamador; nunca vai para log, auditoria ou historico.
 *
 * <p>Ordem das verificacoes: perfil, justificativa, formato do token,
 * correlationId, limite por ator, existencia no cofre, integridade. As
 * verificacoes baratas e independentes do cofre vem primeiro, para que uma
 * solicitacao invalida nunca toque o dado protegido.
 */
public class DetokenizationService {

    private static final Logger log = LoggerFactory.getLogger(DetokenizationService.class);
    private static final int MAX_LIST_LIMIT = 200;

    private final TokenVault vault;
    private final ValueCipher cipher;
    private final DetokenizationRequestLog requestLog;
    private final AuditPort auditPort;
    private final DetokenizationPolicy policy;
    private final Clock clock;

    public DetokenizationService(TokenVault vault, ValueCipher cipher, DetokenizationRequestLog requestLog,
                                 AuditPort auditPort, DetokenizationPolicy policy, Clock clock) {
        this.vault = Objects.requireNonNull(vault);
        this.cipher = Objects.requireNonNull(cipher);
        this.requestLog = Objects.requireNonNull(requestLog);
        this.auditPort = Objects.requireNonNull(auditPort);
        this.policy = Objects.requireNonNull(policy);
        this.clock = Objects.requireNonNull(clock);
    }

    public DetokenizationResult detokenize(DetokenizationCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        UUID requestId = UUID.randomUUID();
        Instant now = clock.instant();
        String actor = command.actor() == null || command.actor().isBlank() ? "unknown" : command.actor();
        Optional<SensitiveDataType> tokenType = TokenFormat.typeOf(command.token());
        String safeToken = tokenType.isPresent() ? command.token() : LogSafe.redact(truncate(command.token(), 80));
        Attempt attempt = new Attempt(requestId, now, actor, command, safeToken, tokenType.orElse(null));

        if (!policy.allows(command.role())) {
            return deny(attempt, DetokenizationDenialReason.ROLE_NOT_ALLOWED);
        }
        Optional<DetokenizationDenialReason> justificationProblem = policy.checkJustification(command.justification());
        if (justificationProblem.isPresent()) {
            return deny(attempt, justificationProblem.get());
        }
        if (tokenType.isEmpty()) {
            return deny(attempt, DetokenizationDenialReason.INVALID_TOKEN);
        }
        if (!isValidCorrelationId(command.correlationId())) {
            return deny(attempt, DetokenizationDenialReason.INVALID_CORRELATION_ID);
        }
        long recentAttempts = requestLog.countAttemptsSince(actor, now.minus(policy.window()));
        if (policy.exceedsRateLimit(recentAttempts)) {
            return deny(attempt, DetokenizationDenialReason.RATE_LIMITED);
        }
        Optional<VaultEntry> entry = vault.find(command.token());
        if (entry.isEmpty()) {
            return deny(attempt, DetokenizationDenialReason.TOKEN_NOT_FOUND);
        }
        String value;
        try {
            value = cipher.decrypt(entry.get().value(), entry.get().token());
        } catch (VaultIntegrityException e) {
            return deny(attempt, DetokenizationDenialReason.INTEGRITY_FAILURE);
        }
        return grant(attempt, entry.get().type(), value);
    }

    /** Historico para revisao do auditor, mais recentes primeiro. */
    public List<DetokenizationRecord> recent(String actor, int limit) {
        int bounded = Math.max(1, Math.min(limit, MAX_LIST_LIMIT));
        return requestLog.findRecent(actor == null || actor.isBlank() ? null : actor, bounded);
    }

    private DetokenizationResult grant(Attempt attempt, SensitiveDataType type, String value) {
        persist(attempt, DetokenizationOutcome.GRANTED, null);
        log.info("Detokenization granted requestId={} actor={} tokenType={}", attempt.requestId, attempt.actor, type);
        return new DetokenizationResult(attempt.requestId, DetokenizationOutcome.GRANTED, null, attempt.safeToken,
                type, value, DataMasker.mask(type, value), attempt.requestedAt);
    }

    private DetokenizationResult deny(Attempt attempt, DetokenizationDenialReason reason) {
        persist(attempt, DetokenizationOutcome.DENIED, reason);
        log.warn("Detokenization denied requestId={} actor={} reason={}", attempt.requestId, attempt.actor, reason);
        return new DetokenizationResult(attempt.requestId, DetokenizationOutcome.DENIED, reason, attempt.safeToken,
                attempt.tokenType, null, null, attempt.requestedAt);
    }

    private void persist(Attempt attempt, DetokenizationOutcome outcome, DetokenizationDenialReason reason) {
        String justification = LogSafe.redact(attempt.command.justification());
        String correlationId = isValidCorrelationId(attempt.command.correlationId())
                ? attempt.command.correlationId() : LogSafe.redact(truncate(attempt.command.correlationId(), 80));
        String role = attempt.command.role() == null ? "UNKNOWN" : attempt.command.role().name();

        requestLog.record(new DetokenizationRecord(attempt.requestId, attempt.actor, role, attempt.safeToken,
                attempt.tokenType, justification, correlationId, outcome, reason, attempt.requestedAt));

        Map<String, String> details = new LinkedHashMap<>();
        details.put("requestId", attempt.requestId.toString());
        details.put("actorRole", role);
        details.put("token", attempt.safeToken);
        details.put("tokenType", attempt.tokenType == null ? "UNKNOWN" : attempt.tokenType.name());
        details.put("justification", justification);
        details.put("outcome", outcome.name());
        if (reason != null) {
            details.put("reason", reason.name());
        }
        if (correlationId != null && !correlationId.isBlank()) {
            details.put("correlationId", correlationId);
        }
        AuditEventType type = outcome == DetokenizationOutcome.GRANTED
                ? AuditEventType.DETOKENIZATION_GRANTED : AuditEventType.DETOKENIZATION_DENIED;
        auditPort.record(new AuditEvent(UUID.randomUUID(), type, attempt.actor, attempt.requestedAt, details));
    }

    private static boolean isValidCorrelationId(String correlationId) {
        if (correlationId == null || correlationId.isBlank()) {
            return true;
        }
        try {
            UUID.fromString(correlationId.trim());
            return correlationId.trim().length() == 36;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return "";
        }
        return value.length() > max ? value.substring(0, max) : value;
    }

    private record Attempt(UUID requestId, Instant requestedAt, String actor, DetokenizationCommand command,
                           String safeToken, SensitiveDataType tokenType) {
    }
}
