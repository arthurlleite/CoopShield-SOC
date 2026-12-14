package com.coopshield.soc.dataprotection.domain;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Renderizacao segura para log, auditoria e mensagens de erro (RNF-02).
 *
 * <p>{@link #redact(String)} varre texto livre (ex.: a justificativa digitada
 * por um analista, um token malformado enviado por engano) e substitui por
 * sua forma mascarada qualquer trecho que o classificador reconheca como
 * dado sensivel pelo formato. {@link #summarize(ClassificationResult)}
 * descreve uma classificacao apenas por caminho e tipo, nunca por valor.
 */
public final class LogSafe {

    private static final SensitiveDataClassifier CLASSIFIER = new SensitiveDataClassifier();

    // Candidatos amplos; cada um so e mascarado se o classificador confirmar o tipo pelo valor.
    private static final Pattern CANDIDATES = Pattern.compile(
            "[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"
                    + "|\\+55\\s?\\(?\\d{2}\\)?\\s?9?\\d{4}-?\\d{4}"
                    + "|\\(\\d{2}\\)\\s?9?\\d{4}-?\\d{4}"
                    + "|\\d{2}\\.\\d{3}\\.\\d{3}/\\d{4}-\\d{2}"
                    + "|\\d(?:[ .\\-/]?\\d){10,18}");

    private static final int MAX_LENGTH = 500;

    private LogSafe() {
    }

    public static String redact(String text) {
        if (text == null) {
            return "";
        }
        String bounded = text.length() > MAX_LENGTH ? text.substring(0, MAX_LENGTH) : text;
        Matcher matcher = CANDIDATES.matcher(bounded);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            String candidate = matcher.group();
            Optional<SensitiveDataType> type = CLASSIFIER.byValue(candidate.trim());
            String replacement = type.map(t -> DataMasker.mask(t, candidate))
                    .orElseGet(() -> looksLikeLongNumber(candidate) ? DataMasker.generic(candidate) : candidate);
            matcher.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(out);
        return out.toString().replaceAll("[\\r\\n\\t]", " ");
    }

    /** Ex.: {@code RESTRICTED [metadata.customerCpf:CPF, metadata.email:EMAIL]}. */
    public static String summarize(ClassificationResult result) {
        return result.classification() + " " + result.sensitiveFields().stream()
                .map(field -> field.path() + ":" + field.type())
                .collect(Collectors.joining(", ", "[", "]"));
    }

    /** Sequencias longas de digitos (11+) sao tratadas como identificadores e mascaradas por precaucao. */
    private static boolean looksLikeLongNumber(String candidate) {
        return candidate.replaceAll("\\D", "").length() >= 11;
    }
}
