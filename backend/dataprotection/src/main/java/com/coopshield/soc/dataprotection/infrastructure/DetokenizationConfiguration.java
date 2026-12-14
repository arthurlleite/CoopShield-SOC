package com.coopshield.soc.dataprotection.infrastructure;

import com.coopshield.soc.audit.application.AuditPort;
import com.coopshield.soc.dataprotection.application.DetokenizationRequestLog;
import com.coopshield.soc.dataprotection.application.DetokenizationService;
import com.coopshield.soc.dataprotection.application.TokenVault;
import com.coopshield.soc.dataprotection.application.ValueCipher;
import com.coopshield.soc.dataprotection.domain.DetokenizationPolicy;
import com.coopshield.soc.dataprotection.infrastructure.mongo.MongoDetokenizationRequestLog;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.time.Clock;
import java.time.Duration;

/** Composicao da destokenizacao controlada (RF-07) - ver docs/adr/ADR-018-protecao-de-dados-implementacao.md. */
@Configuration
public class DetokenizationConfiguration {

    @Bean
    public DetokenizationPolicy detokenizationPolicy(DataProtectionProperties properties) {
        DataProtectionProperties.Detokenization config = properties.getDetokenization();
        return new DetokenizationPolicy(config.getMinJustificationLength(), config.getMaxJustificationLength(),
                config.getMaxRequestsPerHour(), Duration.ofHours(1));
    }

    @Bean
    public DetokenizationRequestLog detokenizationRequestLog(MongoTemplate mongoTemplate) {
        return new MongoDetokenizationRequestLog(mongoTemplate);
    }

    @Bean
    public DetokenizationService detokenizationService(TokenVault vault, ValueCipher cipher,
                                                       DetokenizationRequestLog requestLog, AuditPort auditPort,
                                                       DetokenizationPolicy policy) {
        return new DetokenizationService(vault, cipher, requestLog, auditPort, policy, Clock.systemUTC());
    }
}
