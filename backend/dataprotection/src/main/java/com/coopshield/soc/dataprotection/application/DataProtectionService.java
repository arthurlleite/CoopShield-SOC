package com.coopshield.soc.dataprotection.application;

import com.coopshield.soc.dataprotection.domain.ClassificationResult;
import com.coopshield.soc.dataprotection.domain.DataMasker;
import com.coopshield.soc.dataprotection.domain.SensitiveDataClassifier;
import com.coopshield.soc.dataprotection.domain.SensitiveField;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Implementa a tokenizacao do pipeline (RF-04/RF-05): classifica os campos,
 * troca cada valor sensivel por seu token deterministico e garante que o
 * valor original esteja cifrado no cofre antes de devolver o resultado. A
 * ordem importa: o cofre e gravado antes de o token sair deste servico,
 * entao todo token persistido/publicado pelo pipeline e destokenizavel.
 */
public class DataProtectionService implements EventDataProtection {

    private final SensitiveDataClassifier classifier;
    private final TokenGenerator tokenGenerator;
    private final ValueCipher cipher;
    private final TokenVault vault;
    private final Clock clock;

    public DataProtectionService(SensitiveDataClassifier classifier, TokenGenerator tokenGenerator,
                                 ValueCipher cipher, TokenVault vault, Clock clock) {
        this.classifier = Objects.requireNonNull(classifier);
        this.tokenGenerator = Objects.requireNonNull(tokenGenerator);
        this.cipher = Objects.requireNonNull(cipher);
        this.vault = Objects.requireNonNull(vault);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public ProtectedFields protect(Map<String, String> fieldsByPath) {
        Map<String, String> input = fieldsByPath == null ? Map.of() : fieldsByPath;
        ClassificationResult classification = classifier.classify(input);
        Map<String, String> protectedValues = new LinkedHashMap<>(input);
        for (SensitiveField field : classification.sensitiveFields()) {
            String original = input.get(field.path());
            protectedValues.put(field.path(), tokenize(field, original));
        }
        return new ProtectedFields(protectedValues, classification.classification(), classification.sensitiveFields());
    }

    /**
     * Pre-visualizacao da classificacao para o laboratorio: nao gera token,
     * nao grava no cofre e devolve apenas valores mascarados.
     */
    public ClassificationPreview preview(Map<String, String> fieldsByPath) {
        Map<String, String> input = fieldsByPath == null ? Map.of() : fieldsByPath;
        ClassificationResult classification = classifier.classify(input);
        List<ClassificationPreview.Field> fields = classification.sensitiveFields().stream()
                .map(field -> new ClassificationPreview.Field(field.path(), field.type(), field.detectedBy(),
                        field.rule(), field.type().classification(),
                        DataMasker.mask(field.type(), input.get(field.path()))))
                .toList();
        return new ClassificationPreview(classification.classification(), fields);
    }

    private String tokenize(SensitiveField field, String original) {
        String token = tokenGenerator.tokenFor(field.type(), field.type().canonicalize(original));
        if (!vault.contains(token)) {
            EncryptedValue encrypted = cipher.encrypt(original.trim(), token);
            vault.storeIfAbsent(new VaultEntry(token, field.type(), encrypted, clock.instant()));
        }
        return token;
    }
}
