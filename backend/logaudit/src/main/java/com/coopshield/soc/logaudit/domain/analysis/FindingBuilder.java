package com.coopshield.soc.logaudit.domain.analysis;

import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.Evidence;
import com.coopshield.soc.logaudit.domain.model.LogRecord;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;

/**
 * Montagem de {@link AuditFinding} a partir das evidencias: deduz usuarios,
 * IPs, ativos, primeira/ultima ocorrencia e amostra de evidencias, para que
 * cada detector so precise declarar o que e especifico dele.
 */
public final class FindingBuilder {

    /** Quantidade maxima de evidencias detalhadas por achado (o total vai em evidenceCount). */
    public static final int MAX_EVIDENCE = 25;

    private final String detectorId;
    private String title;
    private String category;
    private String description;
    private int likelihood = 3;
    private int impact = 3;
    private String mitreTechnique;
    private String mitreTactic;
    private String killChainPhase;
    private List<String> isoControls = List.of();
    private List<String> nistCsf = List.of();
    private String recommendation;
    private String falsePositiveNotes;
    private final List<LogRecord> evidence = new ArrayList<>();
    private final TreeSet<String> extraAssets = new TreeSet<>();

    private FindingBuilder(String detectorId) {
        this.detectorId = detectorId;
    }

    public static FindingBuilder of(String detectorId) {
        return new FindingBuilder(detectorId);
    }

    public FindingBuilder title(String value) { this.title = value; return this; }
    public FindingBuilder category(String value) { this.category = value; return this; }
    public FindingBuilder description(String value) { this.description = value; return this; }
    public FindingBuilder likelihood(int value) { this.likelihood = clamp(value); return this; }
    public FindingBuilder impact(int value) { this.impact = clamp(value); return this; }
    public FindingBuilder mitre(String technique, String tactic) {
        this.mitreTechnique = technique;
        this.mitreTactic = tactic;
        return this;
    }
    public FindingBuilder killChain(String value) { this.killChainPhase = value; return this; }
    public FindingBuilder iso(String... controls) { this.isoControls = List.of(controls); return this; }
    public FindingBuilder nist(String... subcategories) { this.nistCsf = List.of(subcategories); return this; }
    public FindingBuilder recommendation(String value) { this.recommendation = value; return this; }
    public FindingBuilder falsePositives(String value) { this.falsePositiveNotes = value; return this; }
    public FindingBuilder evidence(Collection<LogRecord> records) { this.evidence.addAll(records); return this; }
    public FindingBuilder asset(String value) {
        if (value != null) {
            extraAssets.add(value);
        }
        return this;
    }

    public AuditFinding build() {
        List<LogRecord> sorted = evidence.stream().distinct()
                .sorted(Comparator.comparing(LogRecord::timestamp)).toList();
        TreeSet<String> users = new TreeSet<>();
        TreeSet<String> ips = new TreeSet<>();
        TreeSet<String> assets = new TreeSet<>(extraAssets);
        for (LogRecord r : sorted) {
            addIfPresent(users, r.userName());
            addIfPresent(users, r.targetUserName());
            addIfPresent(ips, r.sourceIp());
            addIfPresent(ips, r.destinationIp());
            addIfPresent(assets, r.sourceMac());
            addIfPresent(assets, r.hostName());
        }
        Instant first = sorted.isEmpty() ? null : sorted.getFirst().timestamp();
        Instant last = sorted.isEmpty() ? null : sorted.getLast().timestamp();
        List<Evidence> sample = sorted.stream().limit(MAX_EVIDENCE).map(Evidence::of).toList();
        return new AuditFinding(null, detectorId, Objects.requireNonNull(title), category, description, likelihood,
                impact, mitreTechnique, mitreTactic, killChainPhase, isoControls, nistCsf, List.copyOf(users),
                List.copyOf(ips), List.copyOf(assets), first, last, sorted.size(), sample, recommendation,
                falsePositiveNotes);
    }

    private static void addIfPresent(TreeSet<String> set, String value) {
        if (value != null && !value.isBlank()) {
            set.add(value);
        }
    }

    private static int clamp(int value) {
        return Math.max(1, Math.min(5, value));
    }
}
