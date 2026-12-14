package com.coopshield.soc.logaudit.domain.analysis;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class Ipv4Test {

    @ParameterizedTest
    @ValueSource(strings = {"10.0.0.1", "172.16.50.20", "172.31.255.255", "192.168.1.1"})
    void privateRanges(String ip) {
        assertThat(Ipv4.isPrivate(ip)).isTrue();
        assertThat(Ipv4.isExternal(ip)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"203.0.113.66", "198.51.100.1", "172.32.0.1", "8.8.8.8"})
    void externalRanges(String ip) {
        assertThat(Ipv4.isExternal(ip)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "1.2.3", "256.1.1.1", "a.b.c.d", "1.2.3.4.5", "01234.1.1.1"})
    void invalidAddresses(String ip) {
        assertThat(Ipv4.isValid(ip)).isFalse();
        assertThat(Ipv4.isExternal(ip)).isFalse();
    }

    @Test
    void cidrMembership() {
        assertThat(Ipv4.inCidr("10.10.200.14", "10.10.200.0/24")).isTrue();
        assertThat(Ipv4.inCidr("10.10.201.14", "10.10.200.0/24")).isFalse();
        assertThat(Ipv4.inCidr("198.51.100.200", "198.51.100.128/25")).isTrue();
        assertThat(Ipv4.inCidr("1.2.3.4", "0.0.0.0/0")).isTrue();
    }
}
