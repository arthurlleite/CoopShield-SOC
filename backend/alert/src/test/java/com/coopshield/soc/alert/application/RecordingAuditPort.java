package com.coopshield.soc.alert.application;

import com.coopshield.soc.audit.application.AuditPort;
import com.coopshield.soc.audit.domain.AuditEvent;

import java.util.ArrayList;
import java.util.List;

/** Fake de {@link AuditPort} que guarda os eventos registrados. */
public class RecordingAuditPort implements AuditPort {

    private final List<AuditEvent> events = new ArrayList<>();

    @Override
    public synchronized void record(AuditEvent event) {
        events.add(event);
    }

    public synchronized List<AuditEvent> events() {
        return List.copyOf(events);
    }
}
