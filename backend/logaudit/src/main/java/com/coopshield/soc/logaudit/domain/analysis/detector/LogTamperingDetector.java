package com.coopshield.soc.logaudit.domain.analysis.detector;

import com.coopshield.soc.logaudit.domain.analysis.AnalysisContext;
import com.coopshield.soc.logaudit.domain.analysis.Detector;
import com.coopshield.soc.logaudit.domain.analysis.FindingBuilder;
import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.LogRecord;

import java.util.List;
import java.util.Set;

/**
 * LA-008 - Limpeza ou desativacao de logs de auditoria: tentativa de apagar
 * rastros (anti-forense).
 */
public final class LogTamperingDetector implements Detector {

    public static final String ID = "LA-008";
    private static final Set<String> ACTIONS = Set.of("audit-log-cleared", "logging-disabled", "audit-policy-change");

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<AuditFinding> detect(AnalysisContext context) {
        List<LogRecord> events = context.records().stream().filter(r -> ACTIONS.contains(r.action())).toList();
        if (events.isEmpty()) {
            return List.of();
        }
        LogRecord first = events.getFirst();
        return List.of(FindingBuilder.of(ID)
                .title("Limpeza/desativacao de trilha de auditoria")
                .category("Integridade de logs")
                .description(events.size() + " evento(s) de limpeza ou desativacao de logs, o primeiro por '"
                        + first.userName() + "' em " + first.observerHost()
                        + ". Apagar a trilha de auditoria e tipico da fase final de um ataque.")
                .likelihood(5)
                .impact(4)
                .mitre("T1070.001 Indicator Removal: Clear Windows Event Logs", "Defense Evasion")
                .killChain("Acoes no objetivo (Actions on Objectives)")
                .iso("A.8.15 Registro de logs", "A.8.16 Atividades de monitoramento", "A.5.28 Coleta de evidencias")
                .nist("PR.PS-04", "DE.CM-09")
                .recommendation("Enviar logs em tempo real para repositorio imutavel (WORM/SIEM), restringir o "
                        + "direito de limpar logs, preservar evidencias e abrir incidente.")
                .falsePositives("Rotacao de logs automatizada mal configurada (confirmar origem da acao).")
                .evidence(events)
                .build());
    }
}
