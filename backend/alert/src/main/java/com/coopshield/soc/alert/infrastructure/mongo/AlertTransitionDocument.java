package com.coopshield.soc.alert.infrastructure.mongo;

import com.coopshield.soc.alert.domain.AlertStatus;
import com.coopshield.soc.alert.domain.AlertTransition;

import java.time.Instant;

public class AlertTransitionDocument {

    private String fromStatus;
    private String toStatus;
    private String actor;
    private Instant at;
    private String reason;

    protected AlertTransitionDocument() {
        // Construtor exigido pelo Spring Data para materializacao via reflexao.
    }

    public AlertTransitionDocument(String fromStatus, String toStatus, String actor, Instant at, String reason) {
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.actor = actor;
        this.at = at;
        this.reason = reason;
    }

    public static AlertTransitionDocument fromDomain(AlertTransition transition) {
        return new AlertTransitionDocument(transition.fromStatus().name(), transition.toStatus().name(),
                transition.actor(), transition.at(), transition.reason());
    }

    public AlertTransition toDomain() {
        return new AlertTransition(AlertStatus.valueOf(fromStatus), AlertStatus.valueOf(toStatus), actor, at, reason);
    }
}
