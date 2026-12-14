package com.coopshield.soc.playbook.infrastructure;

import com.coopshield.soc.playbook.application.PlaybookCatalog;
import com.coopshield.soc.playbook.domain.PlaybookRecommender;
import com.coopshield.soc.playbook.infrastructure.yaml.PlaybookYamlLoader;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Composicao dos beans do modulo playbook: o catalogo e carregado de YAML uma
 * unica vez, na criacao do contexto - um playbook invalido impede a aplicacao
 * de subir (falha rapida), ver docs/adr/ADR-017-alertas-incidentes-playbooks.md.
 */
@Configuration
public class PlaybookConfiguration {

    @Bean
    public PlaybookCatalog playbookCatalog() {
        return new PlaybookCatalog(new PlaybookYamlLoader().loadAll(), new PlaybookRecommender());
    }
}
