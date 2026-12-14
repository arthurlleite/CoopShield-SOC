package com.coopshield.soc.logaudit.infrastructure;

import com.coopshield.soc.logaudit.domain.analysis.GeoIpResolver;
import com.coopshield.soc.logaudit.domain.analysis.Ipv4;
import com.coopshield.soc.logaudit.domain.model.GeoLocation;

import java.util.List;
import java.util.Optional;

/**
 * GeoIP sintetico: mapeia apenas as faixas reservadas para documentacao
 * (RFC 5737) usadas nos dados de demonstracao, e as redes privadas para a
 * sede ficticia. Nenhum endereco publico real e classificado. Em producao,
 * troca-se por uma base GeoIP real implementando {@link GeoIpResolver}.
 */
public final class SyntheticGeoIpResolver implements GeoIpResolver {

    private record Range(String cidr, GeoLocation geo) {
    }

    /** Sede ficticia da cooperativa: redes internas (RFC 1918). */
    public static final GeoLocation HEADQUARTERS = new GeoLocation("BR", "Curitiba (sede - rede interna)",
            -25.4284, -49.2733);

    private static final List<Range> RANGES = List.of(
            new Range("198.51.100.0/25", new GeoLocation("BR", "Sao Paulo", -23.5505, -46.6333)),
            new Range("198.51.100.128/25", new GeoLocation("BR", "Curitiba", -25.4284, -49.2733)),
            new Range("192.0.2.0/24", new GeoLocation("PT", "Lisboa", 38.7223, -9.1393)),
            new Range("203.0.113.0/24", new GeoLocation("NL", "Amsterdam (VPS/hosting)", 52.3676, 4.9041)));

    @Override
    public Optional<GeoLocation> resolve(String ip) {
        if (!Ipv4.isValid(ip)) {
            return Optional.empty();
        }
        if (Ipv4.isPrivate(ip)) {
            return Optional.of(HEADQUARTERS);
        }
        return RANGES.stream().filter(r -> Ipv4.inCidr(ip, r.cidr())).map(Range::geo).findFirst();
    }
}
