package com.coopshield.soc.risk.infrastructure.history;

import com.coopshield.soc.risk.application.ActorRiskHistory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Janela deslizante em memoria, por ator. Mesma limitacao conhecida e
 * documentada de {@code InMemoryEventHistory} (modulo {@code detection}, ver
 * ADR-014): estado de uma unica instancia, perdido a reinicio do processo —
 * aceitavel para o MVP educacional de instancia unica (ver
 * docs/adr/ADR-015-motor-de-risco.md).
 */
@Component
public class InMemoryActorRiskHistory implements ActorRiskHistory {

    private static final Duration MAX_RETENTION = Duration.ofHours(24);

    private final ConcurrentHashMap<String, CopyOnWriteArrayList<Instant>> byActor = new ConcurrentHashMap<>();

    @Override
    public void record(String actorUserId, Instant when) {
        CopyOnWriteArrayList<Instant> timestamps = byActor.computeIfAbsent(actorUserId, k -> new CopyOnWriteArrayList<>());
        timestamps.add(when);
        Instant cutoff = when.minus(MAX_RETENTION);
        timestamps.removeIf(t -> t.isBefore(cutoff));
    }

    @Override
    public int countRecent(String actorUserId, Duration window, Instant now) {
        CopyOnWriteArrayList<Instant> timestamps = byActor.get(actorUserId);
        if (timestamps == null) {
            return 0;
        }
        Instant cutoff = now.minus(window);
        int count = 0;
        for (Instant timestamp : timestamps) {
            if (!timestamp.isBefore(cutoff) && !timestamp.isAfter(now)) {
                count++;
            }
        }
        return count;
    }
}
