package com.coopshield.soc.logaudit.domain.model;

import java.util.List;

/** Quantos achados tocam cada controle ISO/IEC 27001:2022, e quais. */
public record ControlCoverage(String control, int findingCount, List<String> findingIds) {
}
