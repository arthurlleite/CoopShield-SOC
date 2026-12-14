package com.coopshield.soc.logaudit.domain.model;

import java.time.Instant;
import java.util.List;

/**
 * Perfil de atividade de um usuario no periodo: quem, de onde (IP, MAC,
 * localidade), quando (primeiro/ultimo acesso, fora do horario) e com que
 * resultado.
 */
public record UserActivity(
        String userName,
        String userId,
        int successfulLogins,
        int failedLogins,
        int offHoursLogins,
        List<String> sourceIps,
        List<String> macAddresses,
        List<String> locations,
        Instant firstSeen,
        Instant lastSeen,
        int findingCount
) {
}
