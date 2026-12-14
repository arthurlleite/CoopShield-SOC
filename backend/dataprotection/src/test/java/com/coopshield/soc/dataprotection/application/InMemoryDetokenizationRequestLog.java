package com.coopshield.soc.dataprotection.application;

import com.coopshield.soc.dataprotection.domain.DetokenizationDenialReason;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Historico de destokenizacao em memoria para testes unitarios. */
public class InMemoryDetokenizationRequestLog implements DetokenizationRequestLog {

    public final List<DetokenizationRecord> records = new ArrayList<>();

    @Override
    public void record(DetokenizationRecord record) {
        records.add(record);
    }

    @Override
    public long countAttemptsSince(String actor, Instant since) {
        return records.stream()
                .filter(r -> r.actor().equals(actor) && !r.requestedAt().isBefore(since)
                        && r.reason() != DetokenizationDenialReason.RATE_LIMITED)
                .count();
    }

    @Override
    public List<DetokenizationRecord> findRecent(String actor, int limit) {
        return records.stream()
                .filter(r -> actor == null || r.actor().equals(actor))
                .sorted(Comparator.comparing(DetokenizationRecord::requestedAt).reversed())
                .limit(limit)
                .toList();
    }
}
