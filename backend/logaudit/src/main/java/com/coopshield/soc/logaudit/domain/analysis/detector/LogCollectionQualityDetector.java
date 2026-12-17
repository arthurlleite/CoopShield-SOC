package com.coopshield.soc.logaudit.domain.analysis.detector;

import com.coopshield.soc.logaudit.domain.analysis.AnalysisContext;
import com.coopshield.soc.logaudit.domain.analysis.Detector;
import com.coopshield.soc.logaudit.domain.analysis.FindingBuilder;
import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.ParseError;
import com.coopshield.soc.logaudit.domain.model.SourceSummary;

import java.util.List;
import java.util.stream.Collectors;

/**
 * LA-014 - Qualidade da coleta: linhas de log que nao puderam ser
 * interpretadas. Log ilegivel e ponto cego de monitoramento.
 */
public final class LogCollectionQualityDetector implements Detector {

    public static final String ID = "LA-014";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<AuditFinding> detect(AnalysisContext context) {
        List<ParseError> errors = context.dataset().parseErrors();
        if (errors.isEmpty()) {
            return List.of();
        }
        String where = errors.stream().map(e -> e.sourceName() + ":" + e.lineNumber() + " (" + e.reason() + ")")
                .limit(10).collect(Collectors.joining("; "));
        int total = context.dataset().sources().stream().mapToInt(SourceSummary::totalLines).sum();
        return List.of(FindingBuilder.of(ID)
                .title("Registros de log ilegíveis ou incompletos (" + errors.size() + ")")
                .category("Integridade de logs")
                .description(errors.size() + " de " + total + " linhas não puderam ser interpretadas: " + where
                        + ". Linhas truncadas ou fora do padrão criam pontos cegos e podem indicar falha no "
                        + "coletor ou adulteração.")
                .likelihood(2)
                .impact(2)
                .mitre("T1562.006 Impair Defenses: Indicator Blocking", "Defense Evasion")
                .killChain("Transversal (monitoramento)")
                .iso("A.8.15 Registro de logs", "A.8.17 Sincronização do relógio")
                .nist("PR.PS-04", "DE.CM-09")
                .recommendation("Padronizar o formato no coletor (syslog RFC 5424/JSON), monitorar a taxa de "
                        + "parsing como KRI e alertar quando uma fonte parar de enviar logs.")
                .falsePositives("Mudança de versão do equipamento alterando o formato do log.")
                .asset(errors.getFirst().sourceName())
                .build());
    }
}
