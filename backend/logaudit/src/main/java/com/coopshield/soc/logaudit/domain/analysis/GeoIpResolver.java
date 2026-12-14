package com.coopshield.soc.logaudit.domain.analysis;

import com.coopshield.soc.logaudit.domain.model.GeoLocation;

import java.util.Optional;

/**
 * Porta de enriquecimento GeoIP. A implementacao padrao usa uma tabela
 * sintetica de faixas de documentacao (RFC 5737) - em producao seria trocada
 * por uma base GeoIP real sem alterar os detectores.
 */
public interface GeoIpResolver {

    Optional<GeoLocation> resolve(String ip);
}
