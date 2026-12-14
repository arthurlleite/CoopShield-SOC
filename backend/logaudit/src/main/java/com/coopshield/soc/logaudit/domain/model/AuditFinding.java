package com.coopshield.soc.logaudit.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Achado de auditoria: um risco observado nos logs, com evidencias
 * rastreaveis ate a linha de origem e mapeamento para os frameworks que um
 * time de risco cibernetico usa no dia a dia.
 *
 * @param id               identificador no relatorio (F-01, F-02...)
 * @param detectorId       detector que gerou o achado (LA-xxx)
 * @param title            titulo curto
 * @param category         categoria de risco (ex.: Credenciais e acesso)
 * @param description      o que foi observado, com numeros
 * @param likelihood       probabilidade de materializacao (1 a 5)
 * @param impact           impacto ao negocio (1 a 5)
 * @param mitreTechnique   tecnica MITRE ATT&CK (ex.: T1110.003 Password Spraying)
 * @param mitreTactic      tatica MITRE ATT&CK
 * @param killChainPhase   fase da Cyber Kill Chain (anatomia do ataque)
 * @param isoControls      controles ISO/IEC 27001:2022 Anexo A / 27002 relacionados
 * @param nistCsf          subcategorias NIST CSF 2.0 relacionadas
 * @param affectedUsers    usuarios envolvidos
 * @param affectedIps      enderecos IP envolvidos
 * @param affectedAssets   hosts/MACs envolvidos
 * @param firstSeen        primeira evidencia
 * @param lastSeen         ultima evidencia
 * @param evidenceCount    total de registros que sustentam o achado
 * @param evidence         amostra das evidencias (limitada)
 * @param recommendation   recomendacao de mitigacao
 * @param falsePositiveNotes quando este achado pode ser legitimo
 */
public record AuditFinding(
        String id,
        String detectorId,
        String title,
        String category,
        String description,
        int likelihood,
        int impact,
        String mitreTechnique,
        String mitreTactic,
        String killChainPhase,
        List<String> isoControls,
        List<String> nistCsf,
        List<String> affectedUsers,
        List<String> affectedIps,
        List<String> affectedAssets,
        Instant firstSeen,
        Instant lastSeen,
        int evidenceCount,
        List<Evidence> evidence,
        String recommendation,
        String falsePositiveNotes
) {

    public AuditFinding {
        Objects.requireNonNull(detectorId, "detectorId must not be null");
        if (likelihood < 1 || likelihood > 5 || impact < 1 || impact > 5) {
            throw new IllegalArgumentException("likelihood and impact must be between 1 and 5");
        }
        isoControls = List.copyOf(isoControls);
        nistCsf = List.copyOf(nistCsf);
        affectedUsers = List.copyOf(affectedUsers);
        affectedIps = List.copyOf(affectedIps);
        affectedAssets = List.copyOf(affectedAssets);
        evidence = List.copyOf(evidence);
    }

    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.READ_ONLY)
    public int riskScore() {
        return likelihood * impact;
    }

    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.READ_ONLY)
    public RiskLevel riskLevel() {
        return RiskLevel.fromMatrixScore(riskScore());
    }

    public AuditFinding withId(String newId) {
        return new AuditFinding(newId, detectorId, title, category, description, likelihood, impact, mitreTechnique,
                mitreTactic, killChainPhase, isoControls, nistCsf, affectedUsers, affectedIps, affectedAssets,
                firstSeen, lastSeen, evidenceCount, evidence, recommendation, falsePositiveNotes);
    }
}
