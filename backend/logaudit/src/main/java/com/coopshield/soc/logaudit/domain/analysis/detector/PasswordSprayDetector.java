package com.coopshield.soc.logaudit.domain.analysis.detector;

import com.coopshield.soc.logaudit.domain.analysis.AnalysisContext;
import com.coopshield.soc.logaudit.domain.analysis.Detector;
import com.coopshield.soc.logaudit.domain.analysis.FindingBuilder;
import com.coopshield.soc.logaudit.domain.analysis.SlidingWindow;
import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.LogRecord;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * LA-002 - Password spraying: a mesma origem falha contra muitos usuarios
 * distintos (poucas tentativas por conta, para escapar do bloqueio).
 */
public final class PasswordSprayDetector implements Detector {

    public static final String ID = "LA-002";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<AuditFinding> detect(AnalysisContext context) {
        Map<String, List<LogRecord>> failuresByIp = context.logins().stream()
                .filter(LogRecord::isFailure)
                .filter(r -> r.sourceIp() != null && r.userName() != null)
                .collect(Collectors.groupingBy(LogRecord::sourceIp, TreeMap::new, Collectors.toList()));
        List<AuditFinding> findings = new ArrayList<>();
        failuresByIp.forEach((ip, failures) -> {
            List<LogRecord> window = SlidingWindow.densest(failures, context.settings().sprayWindow(),
                    context.settings().sprayDistinctUsers(), LogRecord::userName);
            if (window.isEmpty()) {
                return;
            }
            long users = window.stream().map(LogRecord::userName).distinct().count();
            String geo = window.getFirst().geo() != null ? " (" + window.getFirst().geo().label() + ")" : "";
            findings.add(FindingBuilder.of(ID)
                    .title("Password spraying a partir de " + ip)
                    .category("Credenciais e acesso")
                    .description("A origem " + ip + geo + " falhou a autenticação contra " + users
                            + " contas distintas dentro de " + context.settings().sprayWindow().toMinutes()
                            + " min - padrão clássico de spraying (uma senha comum testada em muitas contas).")
                    .likelihood(4)
                    .impact(3)
                    .mitre("T1110.003 Password Spraying", "Credential Access")
                    .killChain("Exploração (Exploitation)")
                    .iso("A.5.17 Informações de autenticação", "A.8.5 Autenticação segura",
                            "A.8.20 Segurança de redes")
                    .nist("PR.AA-03", "DE.CM-01", "DE.AE-02")
                    .recommendation("Bloquear a origem no perímetro/WAF, aplicar limite de tentativas por IP, "
                            + "exigir MFA em todos os acessos externos e proibir senhas comuns (lista de senhas "
                            + "vazadas).")
                    .falsePositives("Proxy/NAT corporativo concentrando vários usuários legitimos atras do mesmo IP.")
                    .evidence(window)
                    .build());
        });
        return findings;
    }
}
