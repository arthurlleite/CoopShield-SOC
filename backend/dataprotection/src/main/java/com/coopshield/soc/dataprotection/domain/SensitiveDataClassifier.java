package com.coopshield.soc.dataprotection.domain;

import com.coopshield.soc.sharedkernel.event.DataClassification;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Classificador deterministico e explicavel de campos sensiveis (RF-04).
 *
 * <p>Duas familias de regra, avaliadas nesta ordem para cada campo:
 * <ol>
 *   <li><b>Nome do campo</b> ({@link DetectionMethod#FIELD_NAME}): o ultimo
 *       segmento do caminho, normalizado (minusculas, sem separadores), e
 *       comparado com termos conhecidos ({@code cpf}, {@code email},
 *       {@code telefone}, {@code cardNumber}, {@code agencia}, {@code nome}...).
 *       Vence mesmo se o valor estiver malformado - o produtor declarou a
 *       intencao, e tokenizar um valor invalido e mais seguro que deixa-lo
 *       em claro.</li>
 *   <li><b>Formato do valor</b> ({@link DetectionMethod#VALUE_PATTERN}):
 *       e-mail, CPF/CNPJ com digitos verificadores validos, cartao de 13 a 19
 *       digitos que passa no Luhn, telefone brasileiro formatado e IPv4.
 *       Padroes deliberadamente estritos (ex.: telefone exige DDD entre
 *       parenteses ou prefixo +55) para nao capturar contagens, codigos HTTP
 *       ou horas usados pelas regras de deteccao.</li>
 * </ol>
 *
 * <p>Valores que ja sao tokens ({@link TokenFormat}) sao ignorados, o que
 * torna a classificacao idempotente.
 */
public class SensitiveDataClassifier {

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$");
    private static final Pattern CPF = Pattern.compile("^\\d{3}\\.?\\d{3}\\.?\\d{3}-?\\d{2}$");
    private static final Pattern CNPJ = Pattern.compile("^\\d{2}\\.?\\d{3}\\.?\\d{3}/?\\d{4}-?\\d{2}$");
    private static final Pattern CARD = Pattern.compile("^\\d(?:[ -]?\\d){12,18}$");
    private static final Pattern PHONE = Pattern.compile(
            "^(?:\\+55\\s?)?\\(\\d{2}\\)\\s?9?\\d{4}-?\\d{4}$|^\\+55\\s?\\d{2}\\s?9?\\d{4}-?\\d{4}$");
    private static final Pattern IPV4 = Pattern.compile(
            "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$");

    private static final Set<String> PERSON_NAME_FIELDS = Set.of(
            "name", "nome", "fullname", "nomecompleto", "firstname", "lastname", "surname", "sobrenome",
            "displayname", "customername", "clientname", "membername", "holdername", "cardholder",
            "cardholdername", "titular", "nometitular", "nomecliente", "nomecooperado", "cooperadonome",
            "cooperadoname", "socialname", "nomesocial", "mothername", "nomemae");
    private static final Set<String> IP_FIELDS = Set.of(
            "ip", "ipaddress", "sourceip", "srcip", "clientip", "remoteip", "destinationip", "dstip",
            "ipv4", "ipv6", "enderecoip");
    private static final Set<String> CARD_EXACT_FIELDS = Set.of("pan", "card", "cartao");
    private static final Set<String> ACCOUNT_EXACT_FIELDS = Set.of("conta", "account", "accountno", "acct");

    public ClassificationResult classify(Map<String, String> fields) {
        List<SensitiveField> sensitive = new ArrayList<>();
        DataClassification level = DataClassification.INTERNAL;
        for (Map.Entry<String, String> entry : fields.entrySet()) {
            Optional<SensitiveField> field = detect(entry.getKey(), entry.getValue());
            if (field.isPresent()) {
                sensitive.add(field.get());
                level = max(level, field.get().type().classification());
            }
        }
        return new ClassificationResult(level, sensitive);
    }

    /** Avalia um unico campo; vazio quando o campo nao e sensivel (ou ja e um token). */
    public Optional<SensitiveField> detect(String path, String value) {
        if (path == null || value == null || value.isBlank() || TokenFormat.isToken(value.trim())) {
            return Optional.empty();
        }
        Optional<SensitiveDataType> byName = byFieldName(normalizedFieldName(path));
        if (byName.isPresent()) {
            return Optional.of(new SensitiveField(path, byName.get(), DetectionMethod.FIELD_NAME,
                    "field-name:" + byName.get().tokenCode()));
        }
        return byValue(value.trim()).map(type -> new SensitiveField(path, type, DetectionMethod.VALUE_PATTERN,
                "value-pattern:" + type.tokenCode()));
    }

    /** Reconhecimento apenas pelo formato do valor (usado tambem pela redacao de texto livre). */
    public Optional<SensitiveDataType> byValue(String value) {
        if (EMAIL.matcher(value).matches()) {
            return Optional.of(SensitiveDataType.EMAIL);
        }
        if (CPF.matcher(value).matches() && DocumentValidators.isValidCpf(value)) {
            return Optional.of(SensitiveDataType.CPF);
        }
        if (CNPJ.matcher(value).matches() && DocumentValidators.isValidCnpj(value)) {
            return Optional.of(SensitiveDataType.CNPJ);
        }
        if (CARD.matcher(value).matches() && DocumentValidators.passesLuhn(value)) {
            return Optional.of(SensitiveDataType.PAYMENT_CARD);
        }
        if (PHONE.matcher(value).matches()) {
            return Optional.of(SensitiveDataType.PHONE);
        }
        if (IPV4.matcher(value).matches()) {
            return Optional.of(SensitiveDataType.IP_ADDRESS);
        }
        return Optional.empty();
    }

    static String normalizedFieldName(String path) {
        String lastSegment = path.substring(path.lastIndexOf('.') + 1);
        return lastSegment.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private static Optional<SensitiveDataType> byFieldName(String name) {
        if (name.isEmpty()) {
            return Optional.empty();
        }
        if (PERSON_NAME_FIELDS.contains(name)) {
            return Optional.of(SensitiveDataType.PERSON_NAME);
        }
        if (IP_FIELDS.contains(name)) {
            return Optional.of(SensitiveDataType.IP_ADDRESS);
        }
        if (name.contains("cpf")) {
            return Optional.of(SensitiveDataType.CPF);
        }
        if (name.contains("cnpj")) {
            return Optional.of(SensitiveDataType.CNPJ);
        }
        if (name.contains("pix")) {
            return Optional.of(SensitiveDataType.PIX_KEY);
        }
        if (name.contains("email") || name.equals("mail")) {
            return Optional.of(SensitiveDataType.EMAIL);
        }
        if (name.contains("phone") || name.contains("telefone") || name.contains("celular")
                || name.contains("whatsapp") || name.equals("fone") || name.equals("mobile")) {
            return Optional.of(SensitiveDataType.PHONE);
        }
        if (name.contains("cardnumber") || name.contains("creditcard") || name.contains("debitcard")
                || name.contains("numerocartao") || CARD_EXACT_FIELDS.contains(name)) {
            return Optional.of(SensitiveDataType.PAYMENT_CARD);
        }
        if (name.contains("accountnumber") || name.contains("bankaccount") || name.contains("numeroconta")
                || name.contains("contacorrente") || ACCOUNT_EXACT_FIELDS.contains(name)) {
            return Optional.of(SensitiveDataType.BANK_ACCOUNT);
        }
        if (name.contains("agencia") || name.contains("agency") || name.contains("branchcode")
                || name.contains("branchnumber")) {
            return Optional.of(SensitiveDataType.BANK_BRANCH);
        }
        return Optional.empty();
    }

    private static DataClassification max(DataClassification a, DataClassification b) {
        return a.ordinal() >= b.ordinal() ? a : b;
    }
}
