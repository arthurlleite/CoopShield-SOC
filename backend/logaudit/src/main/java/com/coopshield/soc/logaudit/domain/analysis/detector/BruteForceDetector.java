package com.coopshield.soc.logaudit.domain.analysis.detector;

import com.coopshield.soc.logaudit.domain.analysis.AnalysisContext;
import com.coopshield.soc.logaudit.domain.analysis.Detector;
import com.coopshield.soc.logaudit.domain.analysis.FindingBuilder;
import com.coopshield.soc.logaudit.domain.analysis.SlidingWindow;
import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.LogRecord;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * LA-001 - Forca bruta contra uma conta: N falhas de login do mesmo usuario
 * dentro da janela. Se houver sucesso logo depois, a conta e tratada como
 * provavelmente comprometida (risco critico).
 */
public final class BruteForceDetector implements Detector {

    public static final String ID = "LA-001";
    private static final Duration SUCCESS_LOOKAHEAD = Duration.ofMinutes(30);

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<AuditFinding> detect(AnalysisContext context) {
        Map<String, List<LogRecord>> loginsByUser = context.logins().stream()
                .filter(r -> r.userName() != null)
                .collect(Collectors.groupingBy(LogRecord::userName, TreeMap::new, Collectors.toList()));
        List<AuditFinding> findings = new ArrayList<>();
        loginsByUser.forEach((user, logins) -> {
            List<LogRecord> failures = logins.stream().filter(LogRecord::isFailure).toList();
            List<LogRecord> burst = SlidingWindow.densest(failures, context.settings().bruteForceWindow(),
                    context.settings().bruteForceFailures(), LogRecord::evidenceRef);
            if (burst.isEmpty()) {
                return;
            }
            LogRecord lastFailure = burst.getLast();
            Optional<LogRecord> success = logins.stream()
                    .filter(LogRecord::isSuccess)
                    .filter(r -> !r.timestamp().isBefore(lastFailure.timestamp()))
                    .filter(r -> Duration.between(lastFailure.timestamp(), r.timestamp())
                            .compareTo(SUCCESS_LOOKAHEAD) <= 0)
                    .findFirst();
            List<LogRecord> evidence = new ArrayList<>(burst);
            success.ifPresent(evidence::add);
            String ips = burst.stream().map(LogRecord::sourceIp).filter(Objects::nonNull)
                    .distinct().collect(Collectors.joining(", "));
            long minutes = Math.max(1, Duration.between(burst.getFirst().timestamp(), lastFailure.timestamp())
                    .toMinutes());
            String description = burst.size() + " falhas de autenticacao da conta '" + user + "' em " + minutes
                    + " min, a partir de " + ips + "."
                    + success.map(s -> " Em seguida houve LOGIN BEM-SUCEDIDO a partir de " + s.sourceIp()
                            + (s.geo() != null ? " (" + s.geo().label() + ")" : "")
                            + ": a conta deve ser tratada como comprometida.").orElse(" Nenhum sucesso subsequente.");
            findings.add(FindingBuilder.of(ID)
                    .title(success.isPresent()
                            ? "Conta provavelmente comprometida por forca bruta: " + user
                            : "Tentativa de forca bruta contra a conta " + user)
                    .category("Credenciais e acesso")
                    .description(description)
                    .likelihood(success.isPresent() ? 5 : 4)
                    .impact(success.isPresent() ? 4 : 3)
                    .mitre(success.isPresent() ? "T1110.001 Password Guessing + T1078 Valid Accounts"
                            : "T1110.001 Password Guessing", "Credential Access")
                    .killChain("Exploracao (Exploitation)")
                    .iso("A.5.17 Informacoes de autenticacao", "A.8.5 Autenticacao segura",
                            "A.8.16 Atividades de monitoramento")
                    .nist("PR.AA-03", "DE.CM-01", "RS.MI-01")
                    .recommendation(success.isPresent()
                            ? "Revogar sessoes ativas, redefinir a senha, exigir MFA resistente a phishing (FIDO2) e "
                                    + "investigar todas as acoes da conta apos o login suspeito."
                            : "Aplicar bloqueio progressivo por conta e por origem, exigir MFA e bloquear a origem "
                                    + "no perimetro.")
                    .falsePositives("Usuario que esqueceu a senha apos troca recente; aplicativo com senha antiga "
                            + "em cache tentando reconectar.")
                    .evidence(evidence)
                    .build());
        });
        return findings;
    }
}
