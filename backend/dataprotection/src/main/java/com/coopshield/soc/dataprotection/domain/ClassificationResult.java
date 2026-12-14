package com.coopshield.soc.dataprotection.domain;

import com.coopshield.soc.sharedkernel.event.DataClassification;

import java.util.List;
import java.util.Objects;

/**
 * Resultado deterministico da classificacao de um conjunto de campos: o
 * nivel do evento (o mais alto entre os campos sensiveis encontrados, com
 * piso {@link DataClassification#INTERNAL}) e a lista explicavel dos
 * campos que motivaram esse nivel.
 */
public record ClassificationResult(DataClassification classification, List<SensitiveField> sensitiveFields) {

    public ClassificationResult {
        Objects.requireNonNull(classification, "classification must not be null");
        sensitiveFields = List.copyOf(sensitiveFields);
    }
}
