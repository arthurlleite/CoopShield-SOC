package com.coopshield.soc.observability.domain;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Converte campos de uma mensagem do pipeline em rotulos de metrica seguros:
 * apenas os campos permitidos pela etapa, com valores normalizados
 * (minusculas, limitados a {@value #MAX_LENGTH} caracteres, so letras,
 * digitos, ponto, hifen e sublinhado, com ao menos uma letra — um valor so
 * de digitos e pontuacao pode ser um CPF, telefone ou IP). Valor ausente ou fora do formato vira
 * {@value #UNKNOWN} — um valor livre nunca chega ao Prometheus.
 */
public final class MetricLabels {

    public static final String UNKNOWN = "unknown";
    static final int MAX_LENGTH = 64;

    private static final Pattern SAFE_VALUE = Pattern.compile("(?=.*[a-z])[a-z0-9._-]{1," + MAX_LENGTH + "}");

    private MetricLabels() {
    }

    public static Map<String, String> of(PipelineStage stage, Map<String, String> fields) {
        Map<String, String> labels = new LinkedHashMap<>();
        for (String field : stage.labelFields()) {
            labels.put(toSnakeCase(field), sanitize(fields.get(field)));
        }
        return labels;
    }

    public static String sanitize(String value) {
        if (value == null) {
            return UNKNOWN;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT).replace(' ', '_');
        return SAFE_VALUE.matcher(normalized).matches() ? normalized : UNKNOWN;
    }

    static String toSnakeCase(String camelCase) {
        StringBuilder snake = new StringBuilder(camelCase.length() + 4);
        for (char c : camelCase.toCharArray()) {
            if (Character.isUpperCase(c)) {
                snake.append('_').append(Character.toLowerCase(c));
            } else {
                snake.append(c);
            }
        }
        return snake.toString();
    }
}
