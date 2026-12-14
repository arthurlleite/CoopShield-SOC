package com.coopshield.soc.logaudit.domain.analysis;

import com.coopshield.soc.logaudit.domain.analysis.detector.BruteForceDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.DataExfiltrationDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.ExposedRemoteServiceDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.ImpossibleTravelDetector;
import com.coopshield.soc.logaudit.domain.analysis.detector.PasswordSprayDetector;
import com.coopshield.soc.logaudit.domain.model.AuditFinding;
import com.coopshield.soc.logaudit.domain.model.KeyRiskIndicator;
import com.coopshield.soc.logaudit.domain.model.LogRecord;
import com.coopshield.soc.logaudit.domain.model.LogSourceType;
import com.coopshield.soc.logaudit.domain.model.RiskLevel;
import com.coopshield.soc.logaudit.domain.model.SourceSummary;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Calcula os indicadores-chave de risco (KRIs) do periodo. Cada KRI tem
 * formula, unidade, limites e controle ISO explicitos - o mesmo painel pode ser
 * acompanhado mes a mes para mostrar tendencia ao comite de riscos.
 */
public final class KriCalculator {

    public List<KeyRiskIndicator> calculate(AnalysisContext context, List<AuditFinding> findings) {
        List<LogRecord> logins = context.logins();
        long failedLogins = logins.stream().filter(LogRecord::isFailure).count();
        double failureRate = logins.isEmpty() ? 0 : 100.0 * failedLogins / logins.size();

        Set<String> attackedAccounts = findings.stream()
                .filter(f -> f.detectorId().equals(BruteForceDetector.ID) || f.detectorId().equals(PasswordSprayDetector.ID))
                .flatMap(f -> f.affectedUsers().stream()).collect(Collectors.toSet());
        Set<String> compromised = findings.stream()
                .filter(f -> (f.detectorId().equals(BruteForceDetector.ID) && f.likelihood() == 5)
                        || f.detectorId().equals(ImpossibleTravelDetector.ID))
                .flatMap(f -> f.affectedUsers().stream()).collect(Collectors.toSet());
        long exposedServices = findings.stream()
                .filter(f -> f.detectorId().equals(ExposedRemoteServiceDetector.ID)).count();

        Set<String> observedMacs = context.observedDeviceMacs();
        Set<String> unknownMacs = new HashSet<>();
        for (String mac : observedMacs) {
            if (context.assetByMac(mac).isEmpty()) {
                unknownMacs.add(mac);
            }
        }
        double inventoryCoverage = !context.hasInventory() || observedMacs.isEmpty() ? 100.0
                : 100.0 * (observedMacs.size() - unknownMacs.size()) / observedMacs.size();

        long offHours = logins.stream().filter(LogRecord::isSuccess)
                .filter(r -> context.isOffHours(r.timestamp())).count();

        double exfilGb = findings.stream().filter(f -> f.detectorId().equals(DataExfiltrationDetector.ID))
                .flatMap(f -> context.records().stream()
                        .filter(r -> r.sourceType() == LogSourceType.NETWORK_FLOW && r.bytesOut() != null)
                        .filter(r -> f.affectedIps().contains(r.sourceIp()) && f.affectedIps().contains(r.destinationIp())))
                .distinct().mapToLong(LogRecord::bytesOut).sum() / (1024.0 * 1024 * 1024);

        List<LogRecord> firewall = context.bySource(LogSourceType.FIREWALL);
        long denied = firewall.stream().filter(r -> AnalysisContext.CONNECTION_DENIED.equals(r.action())).count();
        double deniedRate = firewall.isEmpty() ? 0 : 100.0 * denied / firewall.size();

        int totalLines = context.dataset().sources().stream().mapToInt(SourceSummary::totalLines).sum();
        int parsed = context.dataset().sources().stream().mapToInt(SourceSummary::parsedRecords).sum();
        double parseRate = totalLines == 0 ? 100.0 : 100.0 * parsed / totalLines;

        long criticalOrHigh = findings.stream()
                .filter(f -> f.riskLevel() == RiskLevel.CRITICAL || f.riskLevel() == RiskLevel.HIGH).count();

        return List.of(
                KeyRiskIndicator.of("KRI-01", "Taxa de falhas de autenticacao",
                        failedLogins + " falhas em " + logins.size() + " tentativas de login",
                        round(failureRate), "%", 5, 15, true, "A.8.5 Autenticacao segura"),
                KeyRiskIndicator.of("KRI-02", "Contas sob ataque de credenciais",
                        "Contas alvo de forca bruta ou password spraying", attackedAccounts.size(), "contas",
                        1, 5, true, "A.5.17 Informacoes de autenticacao"),
                KeyRiskIndicator.of("KRI-03", "Contas com indicio de comprometimento",
                        "Forca bruta seguida de sucesso ou viagem impossivel", compromised.size(), "contas",
                        1, 1, true, "A.5.17 Informacoes de autenticacao"),
                KeyRiskIndicator.of("KRI-04", "Servicos administrativos expostos a internet",
                        "RDP/SSH/SMB/WinRM aceitos a partir de IP externo", exposedServices, "servicos",
                        1, 1, true, "A.8.20 Seguranca de redes"),
                KeyRiskIndicator.of("KRI-05", "Cobertura do inventario de ativos",
                        unknownMacs.size() + " de " + observedMacs.size() + " MACs observados fora do inventario",
                        round(inventoryCoverage), "%", 98, 90, false, "A.5.9 Inventario de ativos"),
                KeyRiskIndicator.of("KRI-06", "Logins fora do horario comercial",
                        "Logins bem-sucedidos fora do expediente ou em fim de semana", offHours, "logins",
                        3, 10, true, "A.8.16 Atividades de monitoramento"),
                KeyRiskIndicator.of("KRI-07", "Volume suspeito enviado para fora",
                        "Soma dos fluxos classificados como possivel exfiltracao", round(exfilGb), "GB",
                        0.5, 1, true, "A.8.12 Prevencao de vazamento de dados"),
                KeyRiskIndicator.of("KRI-08", "Trafego bloqueado no firewall",
                        denied + " de " + firewall.size() + " conexoes registradas", round(deniedRate), "%",
                        20, 40, true, "A.8.20 Seguranca de redes"),
                KeyRiskIndicator.of("KRI-09", "Integridade da coleta de logs",
                        parsed + " de " + totalLines + " linhas interpretadas", round(parseRate), "%",
                        99.5, 97, false, "A.8.15 Registro de logs"),
                KeyRiskIndicator.of("KRI-10", "Achados de risco alto ou critico",
                        "Achados que exigem tratamento em ate 7 dias", criticalOrHigh, "achados",
                        1, 3, true, "A.5.7 Inteligencia de ameacas / A.5.24 Gestao de incidentes"));
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
