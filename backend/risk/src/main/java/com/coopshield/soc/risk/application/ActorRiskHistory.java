package com.coopshield.soc.risk.application;

import java.time.Duration;
import java.time.Instant;

/**
 * Contagem de correspondencias de regra recentes por ator, usada para o
 * fator {@code ACTOR_RECURRENCE} — ver docs/adr/ADR-015-motor-de-risco.md
 * sobre a limitacao conhecida da implementacao em memoria (nao distribuida).
 */
public interface ActorRiskHistory {

    void record(String actorUserId, Instant when);

    int countRecent(String actorUserId, Duration window, Instant now);
}
