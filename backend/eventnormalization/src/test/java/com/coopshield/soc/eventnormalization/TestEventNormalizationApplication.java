package com.coopshield.soc.eventnormalization;

import com.coopshield.soc.dataprotection.infrastructure.DataProtectionConfiguration;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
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
 *
 * <p>O {@code ObjectMapper} vive aqui, e nao na configuracao de producao do modulo: sem
 * {@code spring-web}, a autoconfiguracao Jackson nao ativa nos testes isolados. Na
 * aplicacao real um bean de usuario com o mesmo tipo seria avaliado antes da
 * autoconfiguracao e a desligaria, junto com as propriedades {@code spring.jackson.*}.
 */
@SpringBootApplication
@Import(DataProtectionConfiguration.class)
class TestEventNormalizationApplication {

    @Bean
    ObjectMapper objectMapper() {
        return new ObjectMapper().registerModule(new JavaTimeModule());
    }
}
