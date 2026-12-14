package com.coopshield.soc.dataprotection.infrastructure.web;

import java.util.Map;

/** Corpo de {@code POST /api/v1/data-protection/classify}: campos por caminho/nome. */
public record ClassifyRequest(Map<String, String> fields) {

    @Override
    public String toString() {
        return "ClassifyRequest[redacted]";
    }
}
