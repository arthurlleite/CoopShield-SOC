package com.coopshield.soc.incident.domain;

/**
 * Metrica de tempo agregada em segundos inteiros. {@code averageSeconds} e
 * {@code medianSeconds} sao nulos quando nao ha amostras.
 */
public record TimeMetric(Long averageSeconds, Long medianSeconds, int sampleSize) {

    public TimeMetric {
        if (sampleSize < 0) {
            throw new IllegalArgumentException("sampleSize must not be negative");
        }
    }
}
