package com.coopshield.soc.dataprotection.infrastructure;

import com.coopshield.soc.dataprotection.TestKeys;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DataProtectionKeysTest {

    private static String b64(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }

    @Test
    void defaultsAreFlaggedAsLocalOnly() {
        DataProtectionKeys keys = DataProtectionKeys.from(new DataProtectionProperties());

        assertThat(keys.usingDefaultKeys()).isTrue();
        assertThat(keys.encryptionKeyId()).isEqualTo("local-dev-v1");
        assertThat(keys.tokenKey()).hasSize(32);
    }

    @Test
    void blankValuesFallBackToTheLocalDefaults() {
        DataProtectionProperties properties = new DataProtectionProperties();
        properties.getToken().setKey(" ");
        properties.getEncryption().setKey("");

        assertThat(DataProtectionKeys.from(properties).usingDefaultKeys()).isTrue();
    }

    @Test
    void acceptsExplicitKeysAndPreviousKeysForRotation() {
        DataProtectionProperties properties = new DataProtectionProperties();
        properties.getToken().setKey(b64(TestKeys.key(1)));
        properties.getEncryption().setKey(b64(TestKeys.key(2)));
        properties.getEncryption().setKeyId("prod-v2");
        properties.getEncryption().getPreviousKeys().put("prod-v1", b64(TestKeys.key(3)));

        DataProtectionKeys keys = DataProtectionKeys.from(properties);

        assertThat(keys.usingDefaultKeys()).isFalse();
        assertThat(keys.encryptionKeys()).containsOnlyKeys("prod-v2", "prod-v1");
    }

    @Test
    void failsFastOnShortInvalidOrReusedKeysWithoutEchoingTheKey() {
        DataProtectionProperties shortToken = new DataProtectionProperties();
        shortToken.getToken().setKey(b64(new byte[16]));
        assertThatThrownBy(() -> DataProtectionKeys.from(shortToken))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("token.key");

        DataProtectionProperties wrongAesSize = new DataProtectionProperties();
        wrongAesSize.getEncryption().setKey(b64(new byte[24]));
        assertThatThrownBy(() -> DataProtectionKeys.from(wrongAesSize))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("encryption.key");

        DataProtectionProperties notBase64 = new DataProtectionProperties();
        notBase64.getToken().setKey("not base64 at all!!");
        assertThatThrownBy(() -> DataProtectionKeys.from(notBase64))
                .isInstanceOf(IllegalStateException.class).hasMessageNotContaining("not base64 at all!!");

        DataProtectionProperties sameKey = new DataProtectionProperties();
        sameKey.getToken().setKey(b64(TestKeys.key(4)));
        sameKey.getEncryption().setKey(b64(TestKeys.key(4)));
        assertThatThrownBy(() -> DataProtectionKeys.from(sameKey))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("different");
    }
}
