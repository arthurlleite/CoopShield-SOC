package com.coopshield.soc.logaudit.domain.model;

import java.time.Instant;

/** Ponto da linha do tempo de incidente reconstruida a partir dos achados. */
public record TimelineEntry(Instant timestamp, String findingId, RiskLevel level, String killChainPhase,
                            String summary) {
}
