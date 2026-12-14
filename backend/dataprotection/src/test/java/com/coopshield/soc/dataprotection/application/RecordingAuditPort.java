package com.coopshield.soc.dataprotection.application;

import com.coopshield.soc.audit.application.AuditPort;
import com.coopshield.soc.audit.domain.AuditEvent;

import java.util.ArrayList;
import java.util.List;

/** AuditPort que guarda os eventos em memoria para asserts. */
public class RecordingAuditPort implements AuditPort {

    public final List<AuditEvent> events = new ArrayList<>();

    @Override
    public void record(AuditEvent event) {
        events.add(event);
    }
}
