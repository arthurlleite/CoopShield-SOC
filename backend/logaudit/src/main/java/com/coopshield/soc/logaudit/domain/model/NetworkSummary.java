package com.coopshield.soc.logaudit.domain.model;

import java.util.List;

/**
 * Visao de rede do periodo (camadas 2 a 4): volume permitido/bloqueado,
 * protocolos, portas de destino mais acessadas, origens mais bloqueadas,
 * VLANs observadas e maiores transmissoes para fora.
 */
public record NetworkSummary(
        long allowedConnections,
        long deniedConnections,
        List<Count> transports,
        List<Count> topDestinationPorts,
        List<Count> topDeniedSources,
        List<Count> vlans,
        List<Count> topOutboundBytesBySource
) {

    public record Count(String key, long value) {
    }
}
