package com.coopshield.soc.logaudit.domain.analysis;

import com.coopshield.soc.logaudit.domain.model.LogRecord;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Janela deslizante sobre registros em ordem cronologica: devolve o maior
 * trecho em que a quantidade de valores distintos (por {@code key}) atinge o
 * limite. Base comum de forca bruta, spraying, varredura e movimento lateral.
 */
public final class SlidingWindow {

    private SlidingWindow() {
    }

    /**
     * @return registros da janela com mais valores distintos, se esse numero
     *         alcancar {@code threshold}; senao, lista vazia
     */
    public static List<LogRecord> densest(List<LogRecord> chronological, Duration window, int threshold,
                                          Function<LogRecord, Object> key) {
        List<LogRecord> best = List.of();
        long bestDistinct = 0;
        int start = 0;
        for (int end = 0; end < chronological.size(); end++) {
            while (Duration.between(chronological.get(start).timestamp(), chronological.get(end).timestamp())
                    .compareTo(window) > 0) {
                start++;
            }
            List<LogRecord> slice = chronological.subList(start, end + 1);
            long distinct = slice.stream().map(key).distinct().count();
            if (distinct > bestDistinct) {
                bestDistinct = distinct;
                best = new ArrayList<>(slice);
            }
        }
        return bestDistinct >= threshold ? best : List.of();
    }
}
