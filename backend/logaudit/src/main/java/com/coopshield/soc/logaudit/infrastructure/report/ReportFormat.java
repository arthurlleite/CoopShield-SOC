package com.coopshield.soc.logaudit.infrastructure.report;

import com.coopshield.soc.logaudit.domain.model.KriStatus;
import com.coopshield.soc.logaudit.domain.model.RiskLevel;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Formatacao compartilhada pelos renderizadores (datas no fuso do relatorio,
 * escape HTML/CSV, rotulos de nivel de risco).
 */
final class ReportFormat {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private ReportFormat() {
    }

    static String dateTime(Instant instant, String zone) {
        return instant == null ? "-" : DATE_TIME.format(instant.atZone(ZoneId.of(zone)));
    }

    static String html(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(value.length());
        for (char c : value.toCharArray()) {
            switch (c) {
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '&' -> sb.append("&amp;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#39;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * Escapa um campo CSV e neutraliza injecao de formula (CSV injection):
     * valores iniciados por = + - @ ganham apostrofo, como recomenda a OWASP.
     */
    static String csv(Object value) {
        if (value == null) {
            return "";
        }
        String text = String.valueOf(value);
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0 && !isNumber(text)) {
            text = "'" + text;
        }
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return "\"" + text.replace("\"", "\"\"") + "\"";
        }
        return text;
    }

    static String md(String value) {
        return value == null ? "" : value.replace("|", "\\|").replace("\n", " ");
    }

    static String levelColor(RiskLevel level) {
        return switch (level) {
            case CRITICAL -> "#b42318";
            case HIGH -> "#d9480f";
            case MEDIUM -> "#b08800";
            case LOW -> "#2f9e44";
        };
    }

    static String kriColor(KriStatus status) {
        return switch (status) {
            case RED -> "#b42318";
            case AMBER -> "#b08800";
            case GREEN -> "#2f9e44";
        };
    }

    static String kriLabel(KriStatus status) {
        return switch (status) {
            case RED -> "Vermelho";
            case AMBER -> "Ambar";
            case GREEN -> "Verde";
        };
    }

    static String number(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.format(Locale.ROOT, "%.2f", value);
    }

    private static boolean isNumber(String text) {
        try {
            Double.parseDouble(text);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
