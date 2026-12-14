package com.coopshield.soc.dataprotection.domain;

import com.coopshield.soc.sharedkernel.event.DataClassification;

import java.util.Locale;

/**
 * Tipos de dado sensivel reconhecidos pelo classificador, cada um com o
 * nivel de {@link DataClassification} que impoe ao evento e o codigo usado
 * no prefixo do token ({@code tok_<codigo>_...}) - ver
 * docs/adr/ADR-018-protecao-de-dados-implementacao.md.
 *
 * <p>Niveis: identificadores que, sozinhos, permitem fraude ou
 * identificacao inequivoca de uma pessoa (CPF, cartao, conta, chave PIX)
 * sao {@link DataClassification#RESTRICTED}; dados pessoais de contato ou
 * identificacao indireta sao {@link DataClassification#SENSITIVE};
 * endereco IP e telemetria de rede esperada em todo evento de seguranca,
 * pseudonimizada, e por isso {@link DataClassification#INTERNAL}.
 */
public enum SensitiveDataType {

    CPF("cpf", DataClassification.RESTRICTED),
    CNPJ("cnpj", DataClassification.SENSITIVE),
    EMAIL("email", DataClassification.SENSITIVE),
    PHONE("phone", DataClassification.SENSITIVE),
    PAYMENT_CARD("card", DataClassification.RESTRICTED),
    BANK_ACCOUNT("acct", DataClassification.RESTRICTED),
    BANK_BRANCH("agency", DataClassification.SENSITIVE),
    PIX_KEY("pix", DataClassification.RESTRICTED),
    PERSON_NAME("name", DataClassification.SENSITIVE),
    IP_ADDRESS("ip", DataClassification.INTERNAL);

    private final String tokenCode;
    private final DataClassification classification;

    SensitiveDataType(String tokenCode, DataClassification classification) {
        this.tokenCode = tokenCode;
        this.classification = classification;
    }

    public String tokenCode() {
        return tokenCode;
    }

    public DataClassification classification() {
        return classification;
    }

    /**
     * Forma canonica usada para derivar o token: valores equivalentes
     * (ex.: CPF com e sem pontuacao, e-mail com caixa diferente) geram o
     * mesmo token, o que permite correlacao sem expor o valor.
     */
    public String canonicalize(String value) {
        String trimmed = value.trim();
        return switch (this) {
            case CPF, CNPJ, PAYMENT_CARD, PHONE -> trimmed.replaceAll("\\D", "");
            case EMAIL -> trimmed.toLowerCase(Locale.ROOT);
            case PERSON_NAME -> trimmed.replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
            case BANK_ACCOUNT, BANK_BRANCH -> trimmed.replaceAll("[\\s.-]", "").toUpperCase(Locale.ROOT);
            case PIX_KEY, IP_ADDRESS -> trimmed.toLowerCase(Locale.ROOT);
        };
    }

    public static SensitiveDataType fromTokenCode(String code) {
        for (SensitiveDataType type : values()) {
            if (type.tokenCode.equals(code)) {
                return type;
            }
        }
        throw new IllegalArgumentException("unknown token type code");
    }
}
