package com.coopshield.soc.logaudit.domain.analysis.detector;

import com.coopshield.soc.logaudit.domain.analysis.AnalysisContext;
import com.coopshield.soc.logaudit.domain.analysis.Detector;
import com.coopshield.soc.logaudit.domain.analysis.FindingBuilder;
import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.GeoLocation;
import com.coopshield.soc.logaudit.domain.model.LogRecord;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * LA-005 - Viagem impossivel: dois logins bem-sucedidos do mesmo usuario em
 * locais cuja distancia exigiria velocidade acima do limite (haversine sobre
 * as coordenadas GeoIP).
 */
public final class ImpossibleTravelDetector implements Detector {

    public static final String ID = "LA-005";
    private static final double EARTH_RADIUS_KM = 6371.0;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<AuditFinding> detect(AnalysisContext context) {
        Map<String, List<LogRecord>> byUser = context.logins().stream()
                .filter(LogRecord::isSuccess)
                .filter(r -> r.userName() != null && r.geo() != null && r.geo().hasCoordinates())
                .collect(Collectors.groupingBy(LogRecord::userName, TreeMap::new, Collectors.toList()));
        List<AuditFinding> findings = new ArrayList<>();
        byUser.forEach((user, logins) -> {
            for (int i = 1; i < logins.size(); i++) {
                LogRecord previous = logins.get(i - 1);
                LogRecord current = logins.get(i);
                double km = distanceKm(previous.geo(), current.geo());
                if (km < context.settings().impossibleTravelMinKm()) {
                    continue;
                }
                long minutes = Duration.between(previous.timestamp(), current.timestamp()).toMinutes();
                double hours = Math.max(1.0 / 60,
                        Duration.between(previous.timestamp(), current.timestamp()).toSeconds() / 3600.0);
                double speed = km / hours;
                if (speed <= context.settings().impossibleTravelKmh()) {
                    continue;
                }
                findings.add(FindingBuilder.of(ID)
                        .title("Viagem impossivel na conta " + user)
                        .category("Credenciais e acesso")
                        .description(String.format(Locale.ROOT,
                                "Login de '%s' em %s (%s) e, %d min depois, em %s (%s): %.0f km, o que exigiria "
                                        + "%.0f km/h (limite %.0f km/h). Indica credencial usada por terceiro ou "
                                        + "sessao sequestrada.",
                                user, previous.geo().label(), previous.sourceIp(), minutes, current.geo().label(),
                                current.sourceIp(), km, speed, context.settings().impossibleTravelKmh()))
                        .likelihood(4)
                        .impact(4)
                        .mitre("T1078 Valid Accounts", "Initial Access")
                        .killChain("Exploracao (Exploitation)")
                        .iso("A.8.16 Atividades de monitoramento", "A.8.5 Autenticacao segura",
                                "A.5.17 Informacoes de autenticacao")
                        .nist("DE.AE-02", "DE.CM-01", "PR.AA-03")
                        .recommendation("Confirmar com o usuario por canal independente, revogar sessoes e tokens, "
                                + "redefinir credenciais e aplicar acesso condicional por geolocalizacao.")
                        .falsePositives("Uso de VPN pessoal/proxy, ou base GeoIP imprecisa para o provedor.")
                        .evidence(List.of(previous, current))
                        .build());
            }
        });
        return findings;
    }

    public static double distanceKm(GeoLocation a, GeoLocation b) {
        double lat1 = Math.toRadians(a.latitude());
        double lat2 = Math.toRadians(b.latitude());
        double dLat = lat2 - lat1;
        double dLon = Math.toRadians(b.longitude() - a.longitude());
        double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.sqrt(h));
    }
}
