package com.coopshield.soc.incident.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Calculo deterministico das metricas do SOC (RF-16) a partir de instantes
 * ja persistidos - nenhuma aleatoriedade, mesmo resultado para os mesmos
 * dados. Media e mediana em segundos inteiros (truncados); intervalos
 * negativos (relogios desalinhados) contam como zero. Puro: sem I/O.
 */
public final class SocMetricsCalculator {

    public SocMetrics calculate(Collection<AlertSnapshot> alerts, Collection<Incident> incidents, Instant now) {
        List<AlertSnapshot> active = alerts.stream().filter(a -> a.status().active()).toList();
        List<Incident> open = incidents.stream().filter(i -> i.status().open()).toList();

        List<Duration> detection = new ArrayList<>();
        List<Duration> acknowledgement = new ArrayList<>();
        for (AlertSnapshot alert : alerts) {
            detection.add(Duration.between(alert.detectedAt(), alert.createdAt()));
            if (alert.acknowledgedAt() != null) {
                acknowledgement.add(Duration.between(alert.createdAt(), alert.acknowledgedAt()));
            }
        }
        List<Duration> resolution = incidents.stream()
                .filter(i -> i.closedAt() != null)
                .map(i -> Duration.between(i.createdAt(), i.closedAt()))
                .toList();

        return new SocMetrics(now,
                active.size(),
                count(active, LinkedAlertStatus.class, AlertSnapshot::status, LinkedAlertStatus::active),
                count(active, IncidentSeverity.class, AlertSnapshot::severity, s -> true),
                count(alerts, LinkedAlertStatus.class, AlertSnapshot::status, s -> true),
                open.size(),
                count(open, IncidentSeverity.class, Incident::severity, s -> true),
                count(incidents, IncidentStatus.class, Incident::status, s -> true),
                open.stream().filter(i -> i.severity() == IncidentSeverity.CRITICAL).count(),
                aggregate(detection), aggregate(acknowledgement), aggregate(resolution));
    }

    static TimeMetric aggregate(List<Duration> durations) {
        if (durations.isEmpty()) {
            return new TimeMetric(null, null, 0);
        }
        List<Long> seconds = durations.stream().map(d -> Math.max(0L, d.getSeconds())).sorted().toList();
        long sum = seconds.stream().mapToLong(Long::longValue).sum();
        int size = seconds.size();
        long median = size % 2 == 1
                ? seconds.get(size / 2)
                : (seconds.get(size / 2 - 1) + seconds.get(size / 2)) / 2;
        return new TimeMetric(sum / size, median, size);
    }

    /** Conta por chave de enum, devolvendo todas as chaves aceitas pelo filtro (zero quando ausentes). */
    private static <T, E extends Enum<E>> Map<String, Long> count(Collection<T> items, Class<E> type,
                                                                 Function<T, E> key, Predicate<E> include) {
        Map<String, Long> counts = new TreeMap<>(Comparator.comparingInt(
                (String name) -> Enum.valueOf(type, name).ordinal()));
        for (E constant : type.getEnumConstants()) {
            if (include.test(constant)) {
                counts.put(constant.name(), 0L);
            }
        }
        for (T item : items) {
            counts.merge(key.apply(item).name(), 1L, Long::sum);
        }
        return counts;
    }
}
