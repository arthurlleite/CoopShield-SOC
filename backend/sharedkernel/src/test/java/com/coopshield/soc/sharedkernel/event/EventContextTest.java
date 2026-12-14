package com.coopshield.soc.sharedkernel.event;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Invariantes dos objetos de contexto que compoem o {@link EventEnvelope}:
 * nenhum deles aceita identificador em branco.
 */
class EventContextTest {

    @Test
    void actorRequiresUserIdAndRole() {
        assertThat(new Actor("synthetic-user-01", "SOC_ANALYST", null).unit()).isNull();
        assertThatThrownBy(() -> new Actor(" ", "SOC_ANALYST", "unit-01"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("userId");
        assertThatThrownBy(() -> new Actor("synthetic-user-01", "", "unit-01"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("role");
        assertThatThrownBy(() -> new Actor(null, "SOC_ANALYST", "unit-01"))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void targetRequiresTypeAndId() {
        assertThat(new Target("account", "acc-001").resourceId()).isEqualTo("acc-001");
        assertThatThrownBy(() -> new Target(" ", "acc-001"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("resourceType");
        assertThatThrownBy(() -> new Target("account", ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("resourceId");
    }

    @Test
    void deviceContextRequiresDeviceId() {
        assertThat(new DeviceContext("device-01", true).known()).isTrue();
        assertThatThrownBy(() -> new DeviceContext(" ", false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("deviceId");
    }

    @Test
    void networkContextRequiresIpHash() {
        assertThat(new NetworkContext("sha256:abc", "BR-PR").geo()).isEqualTo("BR-PR");
        assertThatThrownBy(() -> new NetworkContext(" ", "BR-PR"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ipHash");
        assertThatThrownBy(() -> new NetworkContext("sha256:abc", null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("geo");
    }
}
