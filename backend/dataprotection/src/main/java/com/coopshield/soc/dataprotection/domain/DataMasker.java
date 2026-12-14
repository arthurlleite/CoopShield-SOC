package com.coopshield.soc.dataprotection.domain;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Mascaramento por tipo para exibicao em tela/API (RF-06). O resultado
 * preserva apenas o minimo util para reconhecimento humano (ex.: os quatro
 * ultimos digitos do cartao) e nunca e reversivel. Quando o valor nao tem o
 * formato esperado para o tipo, cai no mascaramento generico em vez de
 * arriscar expor mais do que deveria.
 */
public final class DataMasker {

    private static final String FULL_MASK = "****";

    private DataMasker() {
    }

    public static String mask(SensitiveDataType type, String value) {
        if (value == null || value.isBlank()) {
            return FULL_MASK;
        }
        String trimmed = value.trim();
        return switch (type) {
            case CPF -> maskCpf(trimmed);
            case CNPJ -> maskCnpj(trimmed);
            case EMAIL -> maskEmail(trimmed);
            case PHONE -> maskPhone(trimmed);
            case PAYMENT_CARD -> maskCard(trimmed);
            case BANK_ACCOUNT, BANK_BRANCH -> keepLast(trimmed, type == SensitiveDataType.BANK_ACCOUNT ? 2 : 1);
            case PIX_KEY -> maskPixKey(trimmed);
            case PERSON_NAME -> maskName(trimmed);
            case IP_ADDRESS -> maskIp(trimmed);
        };
    }

    /** {@code 123.456.789-09 -> ***.456.789-**}. */
    static String maskCpf(String value) {
        String d = value.replaceAll("\\D", "");
        if (d.length() != 11) {
            return generic(value);
        }
        return "***." + d.substring(3, 6) + "." + d.substring(6, 9) + "-**";
    }

    /** {@code 12.345.678/0001-95 -> **.***.678/0001-**}. */
    static String maskCnpj(String value) {
        String d = value.replaceAll("\\D", "");
        if (d.length() != 14) {
            return generic(value);
        }
        return "**.***." + d.substring(5, 8) + "/" + d.substring(8, 12) + "-**";
    }

    /** {@code ana.souza@example.com -> a***@e***.com}. */
    static String maskEmail(String value) {
        int at = value.indexOf('@');
        int lastDot = value.lastIndexOf('.');
        if (at < 1 || lastDot <= at + 1 || lastDot == value.length() - 1) {
            return generic(value);
        }
        return value.charAt(0) + "***@" + value.charAt(at + 1) + "***" + value.substring(lastDot).toLowerCase(Locale.ROOT);
    }

    /** {@code (11) 91234-5678 -> (**) *****-5678}. */
    static String maskPhone(String value) {
        String d = value.replaceAll("\\D", "");
        if (d.length() < 8) {
            return generic(value);
        }
        return "(**) *****-" + d.substring(d.length() - 4);
    }

    /** {@code 4111 1111 1111 1111 -> **** **** **** 1111}. */
    static String maskCard(String value) {
        String d = value.replaceAll("\\D", "");
        if (d.length() < 13) {
            return generic(value);
        }
        return "**** **** **** " + d.substring(d.length() - 4);
    }

    static String maskPixKey(String value) {
        if (value.contains("@")) {
            return maskEmail(value);
        }
        String d = value.replaceAll("\\D", "");
        if (d.length() == 11 && DocumentValidators.isValidCpf(d) && !value.startsWith("+")) {
            return maskCpf(value);
        }
        if (value.startsWith("+") || value.startsWith("(")) {
            return maskPhone(value);
        }
        return generic(value);
    }

    /** {@code Maria da Silva -> M*** d*** S***}. */
    static String maskName(String value) {
        return Arrays.stream(value.trim().split("\\s+"))
                .map(part -> part.charAt(0) + "***")
                .collect(Collectors.joining(" "));
    }

    /** {@code 203.0.113.10 -> 203.***.***.***}. */
    static String maskIp(String value) {
        if (value.matches("^\\d{1,3}(\\.\\d{1,3}){3}$")) {
            return value.substring(0, value.indexOf('.')) + ".***.***.***";
        }
        return generic(value);
    }

    /** Mantem os {@code visible} ultimos caracteres alfanumericos; o restante vira '*'. */
    static String keepLast(String value, int visible) {
        String compact = value.replaceAll("[^A-Za-z0-9]", "");
        if (compact.length() <= visible + 2) {
            return FULL_MASK;
        }
        return "*".repeat(compact.length() - visible) + compact.substring(compact.length() - visible);
    }

    /** Valores curtos sao mascarados por inteiro; longos mantem os dois ultimos caracteres. */
    static String generic(String value) {
        if (value.length() <= 6) {
            return FULL_MASK;
        }
        return "*".repeat(Math.min(value.length() - 2, 12)) + value.substring(value.length() - 2);
    }
}
