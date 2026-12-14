package com.coopshield.soc.dataprotection.domain;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Formato publico dos tokens: {@code tok_<codigo-do-tipo>_<32 caracteres base64url>}
 * (ex.: {@code tok_cpf_Q2x...}). O prefixo torna o token reconhecivel em
 * logs, telas e consultas (e evita tokenizar duas vezes o mesmo campo); o
 * corpo e derivado de um HMAC com chave secreta, entao nao revela nada sobre
 * o valor original.
 */
public final class TokenFormat {

    public static final String PREFIX = "tok_";
    public static final int BODY_LENGTH = 32;

    private static final Pattern TOKEN = Pattern.compile("^tok_([a-z]{2,8})_([A-Za-z0-9_-]{" + BODY_LENGTH + "})$");

    private TokenFormat() {
    }

    public static String build(SensitiveDataType type, String body) {
        if (body == null || body.length() != BODY_LENGTH) {
            throw new IllegalArgumentException("token body must have " + BODY_LENGTH + " characters");
        }
        return PREFIX + type.tokenCode() + "_" + body;
    }

    public static boolean isToken(String value) {
        return typeOf(value).isPresent();
    }

    /** Tipo codificado no prefixo do token, se o valor for um token bem formado. */
    public static Optional<SensitiveDataType> typeOf(String value) {
        if (value == null) {
            return Optional.empty();
        }
        Matcher matcher = TOKEN.matcher(value);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        try {
            return Optional.of(SensitiveDataType.fromTokenCode(matcher.group(1)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
