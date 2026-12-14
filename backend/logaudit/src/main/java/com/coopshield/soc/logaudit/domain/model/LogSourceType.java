package com.coopshield.soc.logaudit.domain.model;

/**
 * Familia de log de origem de um registro (equivale a {@code event.module} do
 * Elastic Common Schema).
 */
public enum LogSourceType {
    /** Log de firewall no formato netfilter/iptables (syslog RFC 3339). */
    FIREWALL,
    /** Autenticacao e administracao de identidades (VPN, AD/IdP) em JSON Lines. */
    AUTHENTICATION,
    /** Fluxos de rede com volume de bytes (estilo NetFlow/IPFIX) em JSON Lines. */
    NETWORK_FLOW,
    /** Concessoes de endereco DHCP (ISC dhcpd), que ligam IP, MAC e hostname. */
    DHCP
}
