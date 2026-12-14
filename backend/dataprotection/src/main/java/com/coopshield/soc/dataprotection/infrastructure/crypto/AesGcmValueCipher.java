package com.coopshield.soc.dataprotection.infrastructure.crypto;

import com.coopshield.soc.dataprotection.application.EncryptedValue;
import com.coopshield.soc.dataprotection.application.ValueCipher;
import com.coopshield.soc.dataprotection.application.VaultIntegrityException;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.Objects;

/**
 * AES-256-GCM (JCA padrao, "AES/GCM/NoPadding"): IV aleatorio de 96 bits por
 * registro (SecureRandom), tag de 128 bits e o token como dado associado
 * (AAD). Cada valor cifrado leva o {@code keyId} da chave usada; chaves
 * anteriores podem continuar registradas para decifrar valores antigos
 * durante uma rotacao, enquanto novos valores usam sempre a chave ativa.
 */
public class AesGcmValueCipher implements ValueCipher {

    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final String activeKeyId;
    private final Map<String, SecretKeySpec> keysById;
    private final SecureRandom secureRandom;

    public AesGcmValueCipher(String activeKeyId, Map<String, byte[]> keysById, SecureRandom secureRandom) {
        Objects.requireNonNull(activeKeyId, "activeKeyId must not be null");
        Objects.requireNonNull(keysById, "keysById must not be null");
        if (!keysById.containsKey(activeKeyId)) {
            throw new IllegalArgumentException("active key id has no key material");
        }
        keysById.values().forEach(key -> {
            if (key == null || key.length != 32) {
                throw new IllegalArgumentException("encryption keys must have exactly 256 bits");
            }
        });
        this.activeKeyId = activeKeyId;
        this.keysById = keysById.entrySet().stream().collect(java.util.stream.Collectors.toUnmodifiableMap(
                Map.Entry::getKey, entry -> new SecretKeySpec(entry.getValue().clone(), "AES")));
        this.secureRandom = Objects.requireNonNull(secureRandom);
    }

    @Override
    public EncryptedValue encrypt(String plaintext, String associatedData) {
        Objects.requireNonNull(plaintext, "plaintext must not be null");
        Objects.requireNonNull(associatedData, "associatedData must not be null");
        byte[] iv = new byte[IV_BYTES];
        secureRandom.nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, keysById.get(activeKeyId), new GCMParameterSpec(TAG_BITS, iv));
            cipher.updateAAD(associatedData.getBytes(StandardCharsets.UTF_8));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            Base64.Encoder encoder = Base64.getEncoder();
            return new EncryptedValue(activeKeyId, encoder.encodeToString(iv), encoder.encodeToString(ciphertext));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("AES-GCM encryption failed", e);
        }
    }

    @Override
    public String decrypt(EncryptedValue value, String associatedData) {
        Objects.requireNonNull(value, "value must not be null");
        Objects.requireNonNull(associatedData, "associatedData must not be null");
        SecretKeySpec key = keysById.get(value.keyId());
        if (key == null) {
            throw new VaultIntegrityException("no key registered for the stored key id");
        }
        try {
            Base64.Decoder decoder = Base64.getDecoder();
            byte[] iv = decoder.decode(value.iv());
            if (iv.length != IV_BYTES) {
                throw new VaultIntegrityException("stored value failed integrity verification");
            }
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            cipher.updateAAD(associatedData.getBytes(StandardCharsets.UTF_8));
            return new String(cipher.doFinal(decoder.decode(value.ciphertext())), StandardCharsets.UTF_8);
        } catch (AEADBadTagException | IllegalArgumentException e) {
            throw new VaultIntegrityException("stored value failed integrity verification");
        } catch (GeneralSecurityException e) {
            throw new VaultIntegrityException("stored value could not be decrypted");
        }
    }
}
