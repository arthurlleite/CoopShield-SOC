package com.coopshield.soc.identity.infrastructure;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtPropertiesTest {

    @Test
    void usesTheLocalDefaultSecretUntilOneIsConfigured() {
        JwtProperties properties = new JwtProperties();

        assertThat(properties.isUsingLocalDefaultSecret()).isTrue();
        assertThat(properties.getSecret()).isEqualTo(JwtProperties.LOCAL_DEFAULT_SECRET);
    }

    @Test
    void blankSecretFromAnEmptyEnvironmentVariableKeepsTheLocalDefault() {
        JwtProperties properties = new JwtProperties();

        properties.setSecret("   ");

        assertThat(properties.isUsingLocalDefaultSecret()).isTrue();
    }

    @Test
    void configuredSecretReplacesTheLocalDefault() {
        JwtProperties properties = new JwtProperties();

        properties.setSecret("x".repeat(48));

        assertThat(properties.isUsingLocalDefaultSecret()).isFalse();
        assertThat(properties.getSecret()).hasSize(48);
    }
}
