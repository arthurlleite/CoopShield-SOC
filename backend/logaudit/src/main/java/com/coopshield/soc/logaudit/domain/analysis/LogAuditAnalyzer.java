package com.coopshield.soc.logaudit.domain.analysis;

import com.coopshield.soc.logaudit.domain.analysis.detector.BruteForceDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.DataExfiltrationDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.ExposedRemoteServiceDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.ImpossibleTravelDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.IpMacConflictDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.LateralMovementDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.LogCollectionQualityDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.LogTamperingDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.OffHoursAccessDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.PasswordSprayDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.PortScanDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.PrivilegeChangeDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.UnknownDeviceDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.VlanSegregationDetector;
import com.coopshield.soc.logaudit.domain.model.AuditDataset;
import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.ControlCoverage;
import com.coopshield.soc.logaudit.domain.model.KeyRiskIndicator;
import com.coopshield.soc.logaudit.domain.model.KriStatus;
import com.coopshield.soc.logaudit.domain.model.LogAuditReport;
import com.coopshield.soc.logaudit.domain.model.LogRecord;
import com.coopshield.soc.logaudit.domain.model.LogSourceType;
import com.coopshield.soc.logaudit.domain.model.NetworkSummary;
import com.coopshield.soc.logaudit.domain.model.RiskLevel;
import com.coopshield.soc.logaudit.domain.model.SourceSummary;
import com.coopshield.soc.logaudit.domain.model.TimelineEntry;
import com.coopshield.soc.logaudit.domain.model.UserActivity;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Executa a auditoria completa sobre um {@link AuditDataset}: enriquece com
 * GeoIP, roda todos os detectores, classifica os achados pela matriz 5x5 e
 * monta o relatorio (KRIs, plano de acao, linha do tempo, perfis de usuario,
 * visao de rede, cobertura de controles e sumario executivo).
 *
 * <p>Deterministico para a mesma entrada, exceto por {@code reportId} e
 * {@code generatedAt}, informados pelo chamador.
 */
public final class LogAuditAnalyzer {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final AnalysisSettings settings;
    private final GeoIpResolver geoIpResolver;
    private final List<Detector> detectors;
    private final KriCalculator kriCalculator = new KriCalculator();
    private final ActionPlanBuilder actionPlanBuilder = new ActionPlanBuilder();

    public LogAuditAnalyzer(AnalysisSettings settings, GeoIpResolver geoIpResolver) {
        this(settings, geoIpResolver, defaultDetectors());
    }

    public LogAuditAnalyzer(AnalysisSettings settings, GeoIpResolver geoIpResolver, List<Detector> detectors) {
        this.settings = Objects.requireNonNull(settings);
        this.geoIpResolver = Objects.requireNonNull(geoIpResolver);
        this.detectors = List.copyOf(detectors);
    }

    public static List<Detector> defaultDetectors() {
        return List.of(new BruteForceDetector(), new PasswordSprayDetector(), new PortScanDetector(),
                new ExposedRemoteServiceDetector(), new ImpossibleTravelDetector(), new OffHoursAccessDetector(),
                new PrivilegeChangeDetector(), new LogTamperingDetector(), new IpMacConflictDetector(),
                new UnknownDeviceDetector(), new VlanSegregationDetector(), new LateralMovementDetector(),
                new DataExfiltrationDetector(), new LogCollectionQualityDetector());
    }

    public List<Detector> detectors() {
        return detectors;
    }

    public LogAuditReport analyze(AuditDataset rawDataset, String title, String generatedBy, String trigger,
                                  Instant generatedAt) {
        AuditDataset dataset = enrich(rawDataset);
        AnalysisContext context = new AnalysisContext(dataset, settings, geoIpResolver);

        List<AuditFinding> unordered = new ArrayList<>();
        for (Detector detector : detectors) {
            unordered.addAll(detector.detect(context));
        }
        List<AuditFinding> sorted = unordered.stream()
                .sorted(Comparator.comparingInt(AuditFinding::riskScore).reversed()
                        .thenComparing(AuditFinding::firstSeen, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(AuditFinding::detectorId))
                .toList();
        List<AuditFinding> findings = new ArrayList<>();
        for (int i = 0; i < sorted.size(); i++) {
            findings.add(sorted.get(i).withId(String.format("F-%02d", i + 1)));
        }

        List<KeyRiskIndicator> kris = kriCalculator.calculate(context, findings);
        Instant periodStart = dataset.records().isEmpty() ? null : dataset.records().getFirst().timestamp();
        Instant periodEnd = dataset.records().isEmpty() ? null : dataset.records().getLast().timestamp();
        LocalDate reportDate = generatedAt.atZone(settings.timezone()).toLocalDate();
        int overallScore = overallScore(findings);
        RiskLevel overallLevel = findings.isEmpty() ? RiskLevel.LOW : RiskLevel.fromOverallScore(overallScore);
        int totalLines = dataset.sources().stream().mapToInt(SourceSummary::totalLines).sum();
        int parsedRecords = dataset.records().size();

        return new LogAuditReport(
                UUID.randomUUID().toString(),
                title,
                generatedAt,
                generatedBy,
                trigger,
                periodStart,
                periodEnd,
                settings.timezone().getId(),
                dataset.sources(),
                totalLines,
                parsedRecords,
                dataset.parseErrors().size(),
                dataset.assets().size(),
                overallScore,
                overallLevel,
                executiveSummary(context, findings, kris, overallScore, overallLevel, periodStart, periodEnd),
                findings,
                riskMatrix(findings),
                kris,
                actionPlanBuilder.build(findings, reportDate),
                timeline(findings),
                userActivity(context, findings),
                networkSummary(context),
                controlCoverage(findings),
                dataset.records());
    }

    private AuditDataset enrich(AuditDataset dataset) {
        List<LogRecord> enriched = dataset.records().stream().map(r -> {
            if (r.geo() != null || r.sourceIp() == null) {
                return r;
            }
            return geoIpResolver.resolve(r.sourceIp()).map(r::withGeo).orElse(r);
        }).toList();
        return new AuditDataset(enriched, dataset.assets(), dataset.sources(), dataset.parseErrors());
    }

    /**
     * Pontuacao global (0-100): o pior achado pesa 4x (25 -> 100) e cada achado
     * adicional soma metade da sua pontuacao 5x5 - o pior risco domina, mas o
     * acumulo de riscos menores tambem eleva o nivel.
     */
    static int overallScore(List<AuditFinding> findings) {
        if (findings.isEmpty()) {
            return 0;
        }
        int max = findings.stream().mapToInt(AuditFinding::riskScore).max().orElse(0);
        int rest = findings.stream().mapToInt(AuditFinding::riskScore).sum() - max;
        return (int) Math.min(100, Math.round(max * 4 + rest * 0.5));
    }

    /** Matriz probabilidade (linhas 1..5) x impacto (colunas 1..5) com a contagem de achados. */
    static List<List<Integer>> riskMatrix(List<AuditFinding> findings) {
        int[][] matrix = new int[5][5];
        for (AuditFinding f : findings) {
            matrix[f.likelihood() - 1][f.impact() - 1]++;
        }
        List<List<Integer>> rows = new ArrayList<>();
        for (int[] row : matrix) {
            rows.add(java.util.Arrays.stream(row).boxed().toList());
        }
        return rows;
    }

    private static List<TimelineEntry> timeline(List<AuditFinding> findings) {
        List<TimelineEntry> entries = new ArrayList<>();
        for (AuditFinding f : findings) {
            if (f.firstSeen() == null) {
                continue;
            }
            entries.add(new TimelineEntry(f.firstSeen(), f.id(), f.riskLevel(), f.killChainPhase(),
                    "Inicio: " + f.title()));
            if (f.lastSeen() != null && f.lastSeen().isAfter(f.firstSeen())) {
                entries.add(new TimelineEntry(f.lastSeen(), f.id(), f.riskLevel(), f.killChainPhase(),
                        "Ultima evidencia: " + f.title()));
            }
        }
        entries.sort(Comparator.comparing(TimelineEntry::timestamp).thenComparing(TimelineEntry::findingId));
        return entries;
    }

    private static List<UserActivity> userActivity(AnalysisContext context, List<AuditFinding> findings) {
        Map<String, List<LogRecord>> byUser = context.records().stream()
                .filter(r -> r.sourceType() == LogSourceType.AUTHENTICATION && r.userName() != null)
                .collect(Collectors.groupingBy(LogRecord::userName, TreeMap::new, Collectors.toList()));
        List<UserActivity> activity = new ArrayList<>();
        byUser.forEach((user, records) -> {
            List<LogRecord> logins = records.stream().filter(r -> AnalysisContext.LOGIN.equals(r.action())).toList();
            int success = (int) logins.stream().filter(LogRecord::isSuccess).count();
            int failure = (int) logins.stream().filter(LogRecord::isFailure).count();
            int offHours = (int) logins.stream().filter(LogRecord::isSuccess)
                    .filter(r -> context.isOffHours(r.timestamp())).count();
            int findingCount = (int) findings.stream().filter(f -> f.affectedUsers().contains(user)).count();
            activity.add(new UserActivity(
                    user,
                    records.stream().map(LogRecord::userId).filter(Objects::nonNull).findFirst().orElse(null),
                    success, failure, offHours,
                    distinct(records, LogRecord::sourceIp),
                    distinct(records, LogRecord::sourceMac),
                    distinct(records, r -> r.geo() == null ? null : r.geo().label()),
                    records.getFirst().timestamp(),
                    records.getLast().timestamp(),
                    findingCount));
        });
        activity.sort(Comparator.comparingInt(UserActivity::findingCount).reversed()
                .thenComparing(Comparator.comparingInt(UserActivity::failedLogins).reversed())
                .thenComparing(UserActivity::userName));
        return activity;
    }

    private static NetworkSummary networkSummary(AnalysisContext context) {
        List<LogRecord> firewall = context.bySource(LogSourceType.FIREWALL);
        List<LogRecord> network = context.records().stream()
                .filter(r -> r.sourceType() == LogSourceType.FIREWALL || r.sourceType() == LogSourceType.NETWORK_FLOW)
                .toList();
        long allowed = firewall.stream().filter(r -> AnalysisContext.CONNECTION_ALLOWED.equals(r.action())).count();
        long denied = firewall.stream().filter(r -> AnalysisContext.CONNECTION_DENIED.equals(r.action())).count();
        Map<String, Long> bytesBySource = new TreeMap<>();
        context.bySource(LogSourceType.NETWORK_FLOW).stream()
                .filter(r -> r.bytesOut() != null && Ipv4.isExternal(r.destinationIp()))
                .forEach(r -> bytesBySource.merge(context.describeIp(r.sourceIp()), r.bytesOut(), Long::sum));
        return new NetworkSummary(
                allowed,
                denied,
                top(network.stream().map(r -> r.transport() == null ? null : r.transport().toUpperCase())
                        .filter(Objects::nonNull).collect(Collectors.groupingBy(Function.identity(),
                                Collectors.counting())), 5),
                top(network.stream().map(LogRecord::destinationPort).filter(Objects::nonNull)
                        .collect(Collectors.groupingBy(String::valueOf, Collectors.counting())), 10),
                top(firewall.stream().filter(r -> AnalysisContext.CONNECTION_DENIED.equals(r.action()))
                        .map(LogRecord::sourceIp).filter(Objects::nonNull)
                        .collect(Collectors.groupingBy(Function.identity(), Collectors.counting())), 10),
                top(context.records().stream().map(LogRecord::vlanId).filter(Objects::nonNull)
                        .collect(Collectors.groupingBy(v -> "VLAN " + v, Collectors.counting())), 10),
                top(bytesBySource, 10));
    }

    private static List<NetworkSummary.Count> top(Map<String, Long> counts, int limit) {
        return counts.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .limit(limit)
                .map(e -> new NetworkSummary.Count(e.getKey(), e.getValue()))
                .toList();
    }

    private static List<ControlCoverage> controlCoverage(List<AuditFinding> findings) {
        Map<String, List<String>> byControl = new TreeMap<>();
        for (AuditFinding f : findings) {
            for (String control : f.isoControls()) {
                byControl.computeIfAbsent(control, k -> new ArrayList<>()).add(f.id());
            }
        }
        return byControl.entrySet().stream()
                .map(e -> new ControlCoverage(e.getKey(), e.getValue().size(), e.getValue()))
                .sorted(Comparator.comparingInt(ControlCoverage::findingCount).reversed()
                        .thenComparing(ControlCoverage::control))
                .toList();
    }

    private List<String> executiveSummary(AnalysisContext context, List<AuditFinding> findings,
                                          List<KeyRiskIndicator> kris, int overallScore, RiskLevel overallLevel,
                                          Instant periodStart, Instant periodEnd) {
        List<String> paragraphs = new ArrayList<>();
        int totalLines = context.dataset().sources().stream().mapToInt(SourceSummary::totalLines).sum();
        String period = periodStart == null ? "sem registros validos"
                : DATE_TIME.format(periodStart.atZone(settings.timezone())) + " a "
                        + DATE_TIME.format(periodEnd.atZone(settings.timezone())) + " (" + settings.timezone() + ")";
        paragraphs.add("Foram auditadas " + context.dataset().sources().size() + " fontes de log (" + totalLines
                + " linhas, " + context.records().size() + " eventos normalizados) do periodo " + period
                + ", confrontadas com um inventario de " + context.dataset().assets().size() + " ativos.");
        if (findings.isEmpty()) {
            paragraphs.add("Nenhum achado de risco foi identificado pelos " + detectors.size()
                    + " detectores executados. Nivel de risco global: Baixo (0/100).");
            return paragraphs;
        }
        Map<RiskLevel, Long> byLevel = findings.stream()
                .collect(Collectors.groupingBy(AuditFinding::riskLevel, () -> new java.util.EnumMap<>(RiskLevel.class),
                        Collectors.counting()));
        paragraphs.add("Nivel de risco global: " + overallLevel.label().toUpperCase() + " (" + overallScore
                + "/100). Foram identificados " + findings.size() + " achados: "
                + byLevel.getOrDefault(RiskLevel.CRITICAL, 0L) + " criticos, "
                + byLevel.getOrDefault(RiskLevel.HIGH, 0L) + " altos, "
                + byLevel.getOrDefault(RiskLevel.MEDIUM, 0L) + " medios e "
                + byLevel.getOrDefault(RiskLevel.LOW, 0L) + " baixos.");
        String top = findings.stream().limit(3)
                .map(f -> f.id() + " - " + f.title() + " (" + f.riskLevel().label() + ")")
                .collect(Collectors.joining("; "));
        paragraphs.add("Principais riscos: " + top + ".");
        TreeSet<String> phases = findings.stream().map(AuditFinding::killChainPhase).filter(Objects::nonNull)
                .collect(Collectors.toCollection(TreeSet::new));
        if (phases.size() >= 3) {
            paragraphs.add("Os achados cobrem " + phases.size() + " fases da Cyber Kill Chain ("
                    + String.join(", ", phases) + "), o que sugere uma intrusao encadeada e nao eventos isolados: "
                    + "recomenda-se tratar o conjunto como incidente de seguranca.");
        }
        long redKris = kris.stream().filter(k -> k.status() == KriStatus.RED).count();
        paragraphs.add(redKris + " de " + kris.size() + " indicadores-chave de risco (KRIs) estao em vermelho. "
                + "O plano de acao anexo traz " + findings.size() + " itens 5W2H com prazos derivados do nivel de "
                + "risco (critico 24h, alto 7 dias, medio 30 dias, baixo 90 dias).");
        Map<String, Long> categories = findings.stream()
                .collect(Collectors.groupingBy(AuditFinding::category, LinkedHashMap::new, Collectors.counting()));
        paragraphs.add("Distribuicao por categoria: " + categories.entrySet().stream()
                .map(e -> e.getKey() + " (" + e.getValue() + ")").collect(Collectors.joining(", ")) + ".");
        return paragraphs;
    }

    private static List<String> distinct(List<LogRecord> records, Function<LogRecord, String> field) {
        return records.stream().map(field).filter(Objects::nonNull).distinct().sorted().toList();
    }
}
