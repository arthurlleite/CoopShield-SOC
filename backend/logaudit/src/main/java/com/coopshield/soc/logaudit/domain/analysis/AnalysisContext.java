package com.coopshield.soc.logaudit.domain.analysis;

import com.coopshield.soc.logaudit.domain.model.Asset;
import com.coopshield.soc.logaudit.domain.model.AuditDataset;
import com.coopshield.soc.logaudit.domain.model.LogRecord;
import com.coopshield.soc.logaudit.domain.model.LogSourceType;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Dados e premissas compartilhados por todos os detectores de uma auditoria.
 */
public final class AnalysisContext {

    public static final String LOGIN = "user-login";
    public static final String CONNECTION_ALLOWED = "connection-allowed";
    public static final String CONNECTION_DENIED = "connection-denied";
    public static final String NETWORK_FLOW = "network-flow";
    public static final String DHCP_ACK = "dhcp-ack";

    private final AuditDataset dataset;
    private final AnalysisSettings settings;
    private final GeoIpResolver geoIpResolver;
    private final Map<String, Asset> assetsByMac = new HashMap<>();
    private final Map<String, Asset> assetsByIp = new HashMap<>();
    private final Map<String, Asset> assetsByHostname = new HashMap<>();

    public AnalysisContext(AuditDataset dataset, AnalysisSettings settings) {
        this(dataset, settings, ip -> Optional.empty());
    }

    public AnalysisContext(AuditDataset dataset, AnalysisSettings settings, GeoIpResolver geoIpResolver) {
        this.dataset = Objects.requireNonNull(dataset);
        this.settings = Objects.requireNonNull(settings);
        this.geoIpResolver = Objects.requireNonNull(geoIpResolver);
        for (Asset asset : dataset.assets()) {
            if (asset.mac() != null) {
                assetsByMac.put(asset.mac().toLowerCase(Locale.ROOT), asset);
            }
            if (asset.ip() != null) {
                assetsByIp.put(asset.ip(), asset);
            }
            if (asset.hostname() != null) {
                assetsByHostname.put(asset.hostname().toLowerCase(Locale.ROOT), asset);
            }
        }
    }

    public List<LogRecord> records() {
        return dataset.records();
    }

    public AuditDataset dataset() {
        return dataset;
    }

    public AnalysisSettings settings() {
        return settings;
    }

    public boolean hasInventory() {
        return !assetsByMac.isEmpty();
    }

    public List<LogRecord> logins() {
        return records().stream().filter(r -> LOGIN.equals(r.action())).toList();
    }

    public List<LogRecord> bySource(LogSourceType type) {
        return records().stream().filter(r -> r.sourceType() == type).toList();
    }

    public Optional<Asset> assetByMac(String mac) {
        return mac == null ? Optional.empty() : Optional.ofNullable(assetsByMac.get(mac.toLowerCase(Locale.ROOT)));
    }

    public Optional<Asset> assetByIp(String ip) {
        return ip == null ? Optional.empty() : Optional.ofNullable(assetsByIp.get(ip));
    }

    /** Descreve um IP com o hostname do inventario quando conhecido (ex.: 10.10.10.20 (FS-FIN-01)). */
    public String describeIp(String ip) {
        return assetByIp(ip).map(a -> ip + " (" + a.hostname() + ")").orElse(ip);
    }

    /** Geolocalizacao de um IP qualquer (ex.: destino de um fluxo), pela mesma base do enriquecimento. */
    public Optional<com.coopshield.soc.logaudit.domain.model.GeoLocation> geoOf(String ip) {
        return ip == null ? Optional.empty() : geoIpResolver.resolve(ip);
    }

    public boolean isOffHours(Instant instant) {
        ZonedDateTime local = instant.atZone(settings.timezone());
        DayOfWeek day = local.getDayOfWeek();
        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) {
            return true;
        }
        int hour = local.getHour();
        return hour < settings.businessStartHour() || hour >= settings.businessEndHour();
    }

    public boolean isServiceAccount(String userName) {
        if (userName == null) {
            return false;
        }
        String lower = userName.toLowerCase(Locale.ROOT);
        return settings.serviceAccountPrefixes().stream().anyMatch(lower::startsWith);
    }

    public boolean isVpnClient(String ip) {
        return ip != null && settings.vpnPoolCidrs().stream().anyMatch(cidr -> Ipv4.inCidr(ip, cidr));
    }

    /**
     * {@code true} quando o MAC registrado NAO identifica o dispositivo de
     * origem: em trafego roteado (origem externa ou cliente VPN), o firewall
     * so enxerga o MAC do ultimo salto (roteador do provedor/concentrador VPN).
     */
    public boolean macIsFromRoutedHop(LogRecord record) {
        return record.sourceType() == LogSourceType.FIREWALL
                && (Ipv4.isExternal(record.sourceIp()) || isVpnClient(record.sourceIp()));
    }

    /** MACs que identificam dispositivos (exclui o MAC do ultimo salto em trafego roteado). */
    public java.util.Set<String> observedDeviceMacs() {
        return records().stream().filter(r -> r.sourceMac() != null && !macIsFromRoutedHop(r))
                .map(LogRecord::sourceMac).collect(java.util.stream.Collectors.toCollection(java.util.TreeSet::new));
    }

    /**
     * Impacto (1 a 5) dos ativos envolvidos: a maior criticalidade de inventario
     * entre os IPs/MACs informados, ou {@code fallback} quando nenhum e conhecido.
     */
    public int impactOf(Collection<String> ipsOrMacs, int fallback) {
        int max = 0;
        for (String key : ipsOrMacs) {
            Optional<Asset> asset = assetByIp(key).or(() -> assetByMac(key));
            if (asset.isPresent()) {
                max = Math.max(max, asset.get().criticality());
            }
        }
        return max == 0 ? fallback : Math.max(1, Math.min(5, max));
    }
}
