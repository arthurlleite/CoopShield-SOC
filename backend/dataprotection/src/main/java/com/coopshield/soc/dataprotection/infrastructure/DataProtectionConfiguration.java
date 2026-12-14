package com.coopshield.soc.dataprotection.infrastructure;

import com.coopshield.soc.dataprotection.application.DataProtectionService;
import com.coopshield.soc.dataprotection.application.TokenGenerator;
import com.coopshield.soc.dataprotection.application.TokenVault;
import com.coopshield.soc.dataprotection.application.ValueCipher;
import com.coopshield.soc.dataprotection.domain.SensitiveDataClassifier;
import com.coopshield.soc.dataprotection.infrastructure.crypto.AesGcmValueCipher;
import com.coopshield.soc.dataprotection.infrastructure.crypto.HmacSha256TokenGenerator;
import com.coopshield.soc.dataprotection.infrastructure.mongo.MongoTokenVault;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.security.SecureRandom;
import java.time.Clock;

/**
 * Composicao do nucleo de tokenizacao usado pelo pipeline (classificador,
 * HMAC, AES-GCM, cofre). Separado de {@link DetokenizationConfiguration}
 * para que um modulo consumidor (ex.: testes isolados de
 * {@code eventnormalization}) possa importar so a tokenizacao, sem a
 * destokenizacao e sua dependencia de auditoria.
 */
@Configuration
@EnableConfigurationProperties(DataProtectionProperties.class)
public class DataProtectionConfiguration {

    private static final Logger log = LoggerFactory.getLogger(DataProtectionConfiguration.class);

    @Bean
    public DataProtectionKeys dataProtectionKeys(DataProtectionProperties properties) {
        DataProtectionKeys keys = DataProtectionKeys.from(properties);
        if (keys.usingDefaultKeys()) {
            log.warn("dataprotection is using the built-in local-only synthetic keys; set "
                    + "COOPSHIELD_DATAPROTECTION_TOKEN_KEY and COOPSHIELD_DATAPROTECTION_ENCRYPTION_KEY "
                    + "for any use beyond the local synthetic demo");
        }
        return keys;
    }

    @Bean
    public TokenGenerator dataProtectionTokenGenerator(DataProtectionKeys keys) {
        return new HmacSha256TokenGenerator(keys.tokenKey());
    }

    @Bean
    public ValueCipher dataProtectionValueCipher(DataProtectionKeys keys) {
        return new AesGcmValueCipher(keys.encryptionKeyId(), keys.encryptionKeys(), new SecureRandom());
    }

    @Bean
    public TokenVault tokenVault(MongoTemplate mongoTemplate) {
        return new MongoTokenVault(mongoTemplate);
    }

    @Bean
    public SensitiveDataClassifier sensitiveDataClassifier() {
        return new SensitiveDataClassifier();
    }

    @Bean
    public DataProtectionService dataProtectionService(SensitiveDataClassifier classifier, TokenGenerator tokenGenerator,
                                                       ValueCipher cipher, TokenVault vault) {
        return new DataProtectionService(classifier, tokenGenerator, cipher, vault, Clock.systemUTC());
    }
}
