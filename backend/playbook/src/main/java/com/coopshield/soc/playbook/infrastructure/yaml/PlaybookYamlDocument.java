package com.coopshield.soc.playbook.infrastructure.yaml;

import java.util.List;

/**
 * Forma de deserializacao (YAML) de um playbook, conforme o schema
 * documentado em docs/adr/ADR-017-alertas-incidentes-playbooks.md. Campos
 * desconhecidos fazem a leitura falhar (padrao do Jackson), o que pega erros
 * de digitacao no YAML ja na inicializacao.
 */
public record PlaybookYamlDocument(
        String id,
        String name,
        String description,
        String scenario,
        String version,
        List<String> mitreTechniques,
        List<String> applicableRuleIds,
        List<PlaybookStepYamlDocument> steps
) {
}
