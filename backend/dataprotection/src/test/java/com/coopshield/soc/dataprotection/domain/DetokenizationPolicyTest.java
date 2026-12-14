package com.coopshield.soc.dataprotection.domain;

import com.coopshield.soc.sharedkernel.identity.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DetokenizationPolicyTest {

    private final DetokenizationPolicy policy = DetokenizationPolicy.defaults();

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"SOC_ANALYST", "SOC_MANAGER", "AUDITOR"})
    void allowsRolesListedInTheRolesMatrix(Role role) {
        assertThat(policy.allows(role)).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"EMPLOYEE", "BRANCH_MANAGER", "IT_ADMIN"})
    void deniesEveryOtherRole(Role role) {
        assertThat(policy.allows(role)).isFalse();
    }

    @Test
    void deniesMissingRole() {
        assertThat(policy.allows(null)).isFalse();
    }

    @Test
    void requiresJustificationBetweenMinAndMaxLengthAfterTrim() {
        assertThat(policy.checkJustification(null)).contains(DetokenizationDenialReason.INVALID_JUSTIFICATION);
        assertThat(policy.checkJustification("   ")).contains(DetokenizationDenialReason.INVALID_JUSTIFICATION);
        assertThat(policy.checkJustification("   curta demais   ")).contains(DetokenizationDenialReason.INVALID_JUSTIFICATION);
        assertThat(policy.checkJustification("x".repeat(501))).contains(DetokenizationDenialReason.INVALID_JUSTIFICATION);
        assertThat(policy.checkJustification("Investigacao do incidente INC-42 aberto")).isEmpty();
    }

    @Test
    void rateLimitIsReachedAtTheConfiguredNumberOfAttempts() {
        DetokenizationPolicy strict = new DetokenizationPolicy(20, 500, 2, Duration.ofHours(1));

        assertThat(strict.exceedsRateLimit(1)).isFalse();
        assertThat(strict.exceedsRateLimit(2)).isTrue();
    }

    @Test
    void rejectsInconsistentConfiguration() {
        assertThatThrownBy(() -> new DetokenizationPolicy(0, 10, 1, Duration.ofHours(1))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DetokenizationPolicy(20, 10, 1, Duration.ofHours(1))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DetokenizationPolicy(20, 500, 0, Duration.ofHours(1))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DetokenizationPolicy(20, 500, 1, Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
    }
}
