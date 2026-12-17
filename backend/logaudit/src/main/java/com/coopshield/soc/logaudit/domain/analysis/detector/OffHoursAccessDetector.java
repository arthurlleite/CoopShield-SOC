package com.coopshield.soc.logaudit.domain.analysis.detector;

import com.coopshield.soc.logaudit.domain.analysis.AnalysisContext;
import com.coopshield.soc.logaudit.domain.analysis.Detector;
import com.coopshield.soc.logaudit.domain.analysis.FindingBuilder;
import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.LogRecord;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * LA-006 - Logins bem-sucedidos fora do horario comercial ou em fim de
 * semana. Agrupado em um unico achado para nao inundar o relatorio.
 */
public final class OffHoursAccessDetector implements Detector {

    public static final String ID = "LA-006";
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<AuditFinding> detect(AnalysisContext context) {
        List<LogRecord> offHours = context.logins().stream()
                .filter(LogRecord::isSuccess)
                .filter(r -> context.isOffHours(r.timestamp()))
                .toList();
        if (offHours.isEmpty()) {
            return List.of();
        }
        boolean privileged = offHours.stream().anyMatch(r -> context.isServiceAccount(r.userName()));
        String detail = offHours.stream()
                .map(r -> r.userName() + " as " + HOUR.format(r.timestamp().atZone(context.settings().timezone()))
                        + " de " + r.sourceIp())
                .collect(Collectors.joining("; "));
        return List.of(FindingBuilder.of(ID)
                .title("Acessos fora do horário comercial (" + offHours.size() + ")")
                .category("Credenciais e acesso")
                .description(offHours.size() + " login(s) bem-sucedido(s) fora do expediente ("
                        + context.settings().businessStartHour() + "h-" + context.settings().businessEndHour()
                        + "h, " + context.settings().timezone() + ")"
                        + (privileged ? ", incluindo conta de serviço/privilegiada" : "") + ": " + detail + ".")
                .likelihood(privileged ? 4 : 3)
                .impact(3)
                .mitre("T1078 Valid Accounts", "Initial Access / Persistence")
                .killChain("Exploração (Exploitation)")
                .iso("A.8.16 Atividades de monitoramento", "A.5.15 Controle de acesso",
                        "A.8.2 Direitos de acesso privilegiado")
                .nist("DE.CM-03", "PR.AA-05")
                .recommendation("Validar cada acesso com o gestor (plantão ou janela de mudança aprovada?), "
                        + "restringir horário de login por perfil e alertar o SOC em tempo real para contas "
                        + "privilegiadas.")
                .falsePositives("Plantão, janela de manutenção aprovada (GMUD) ou colaborador em outro fuso.")
                .evidence(offHours)
                .build());
    }
}
