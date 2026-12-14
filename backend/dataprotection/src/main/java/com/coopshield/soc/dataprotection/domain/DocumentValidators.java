package com.coopshield.soc.dataprotection.domain;

/**
 * Validacao de digitos verificadores de documentos brasileiros (CPF, CNPJ)
 * e do algoritmo de Luhn (numeros de cartao). Usada pelo classificador para
 * reduzir falsos positivos: uma sequencia qualquer de 11 digitos so e
 * tratada como CPF pelo valor se os digitos verificadores conferirem.
 */
public final class DocumentValidators {

    private DocumentValidators() {
    }

    public static boolean isValidCpf(String value) {
        String digits = value == null ? "" : value.replaceAll("\\D", "");
        if (digits.length() != 11 || allSameDigit(digits)) {
            return false;
        }
        int first = cpfCheckDigit(digits, 9);
        int second = cpfCheckDigit(digits, 10);
        return first == digit(digits, 9) && second == digit(digits, 10);
    }

    public static boolean isValidCnpj(String value) {
        String digits = value == null ? "" : value.replaceAll("\\D", "");
        if (digits.length() != 14 || allSameDigit(digits)) {
            return false;
        }
        int[] firstWeights = {5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};
        int[] secondWeights = {6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};
        return cnpjCheckDigit(digits, firstWeights) == digit(digits, 12)
                && cnpjCheckDigit(digits, secondWeights) == digit(digits, 13);
    }

    /** Luhn sobre numeros de 13 a 19 digitos (faixa de PANs ISO/IEC 7812). */
    public static boolean passesLuhn(String value) {
        String digits = value == null ? "" : value.replaceAll("\\D", "");
        if (digits.length() < 13 || digits.length() > 19 || allSameDigit(digits)) {
            return false;
        }
        int sum = 0;
        boolean doubleIt = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digit(digits, i);
            if (doubleIt) {
                d *= 2;
                if (d > 9) {
                    d -= 9;
                }
            }
            sum += d;
            doubleIt = !doubleIt;
        }
        return sum % 10 == 0;
    }

    private static int cpfCheckDigit(String digits, int length) {
        int sum = 0;
        for (int i = 0; i < length; i++) {
            sum += digit(digits, i) * (length + 1 - i);
        }
        int remainder = (sum * 10) % 11;
        return remainder == 10 ? 0 : remainder;
    }

    private static int cnpjCheckDigit(String digits, int[] weights) {
        int sum = 0;
        for (int i = 0; i < weights.length; i++) {
            sum += digit(digits, i) * weights[i];
        }
        int remainder = sum % 11;
        return remainder < 2 ? 0 : 11 - remainder;
    }

    private static int digit(String digits, int index) {
        return digits.charAt(index) - '0';
    }

    private static boolean allSameDigit(String digits) {
        return digits.chars().distinct().count() == 1;
    }
}
