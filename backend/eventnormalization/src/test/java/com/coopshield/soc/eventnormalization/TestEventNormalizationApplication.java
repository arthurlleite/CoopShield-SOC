package com.coopshield.soc.eventnormalization;

import com.coopshield.soc.dataprotection.infrastructure.DataProtectionConfiguration;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

/**
 * Configuracao minima de bootstrap para os testes {@code @SpringBootTest}
 * deste modulo. O modulo {@code eventnormalization} e uma biblioteca (jar),
 * nao uma aplicacao Spring Boot; esta classe existe apenas para que o
 * mecanismo de busca do Spring Boot Test encontre uma
 * {@code @SpringBootConfiguration} ao rodar os testes isoladamente, com
 * component scan cobrindo os beans do proprio modulo (listener Kafka,
 * repositorios Mongo). Desde a Fase 9 importa tambem o nucleo de
 * tokenizacao de {@code dataprotection} (porta {@code EventDataProtection}
 * e cofre de tokens), sem a destokenizacao e sua dependencia de auditoria.
 * A aplicacao real e {@code com.coopshield.soc.app.CoopShieldSocApplication}.
 */
@SpringBootApplication
@Import(DataProtectionConfiguration.class)
class TestEventNormalizationApplication {
}
