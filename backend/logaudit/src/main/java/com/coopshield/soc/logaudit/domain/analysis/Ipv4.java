package com.coopshield.soc.logaudit.domain.analysis;

import java.util.Optional;

/**
 * Utilitarios IPv4 sem resolucao de nomes (nunca usa {@code InetAddress},
 * que poderia disparar consulta DNS durante a auditoria).
 */
public final class Ipv4 {

    private Ipv4() {
    }

    /** Converte "a.b.c.d" em inteiro sem sinal, ou vazio se inválido. */
    public static Optional<Long> toLong(String ip) {
        if (ip == null) {
            return Optional.empty();
        }
        String[] parts = ip.trim().split("\\.");
        if (parts.length != 4) {
            return Optional.empty();
        }
        long value = 0;
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 3 || !part.chars().allMatch(Character::isDigit)) {
                return Optional.empty();
            }
            int octet = Integer.parseInt(part);
            if (octet > 255) {
                return Optional.empty();
            }
            value = (value << 8) | octet;
        }
        return Optional.of(value);
    }

    public static boolean isValid(String ip) {
        return toLong(ip).isPresent();
    }

    /** {@code true} se o endereco pertence ao bloco CIDR (ex.: 10.0.0.0/8). */
    public static boolean inCidr(String ip, String cidr) {
        int slash = cidr.indexOf('/');
        if (slash < 0) {
            return false;
        }
        int prefix = Integer.parseInt(cidr.substring(slash + 1));
        Optional<Long> network = toLong(cidr.substring(0, slash));
        Optional<Long> address = toLong(ip);
        if (network.isEmpty() || address.isEmpty() || prefix < 0 || prefix > 32) {
            return false;
        }
        long mask = prefix == 0 ? 0 : (0xFFFFFFFFL << (32 - prefix)) & 0xFFFFFFFFL;
        return (network.get() & mask) == (address.get() & mask);
    }

    /** Enderecos privados RFC 1918 (redes internas). */
    public static boolean isPrivate(String ip) {
        return inCidr(ip, "10.0.0.0/8") || inCidr(ip, "172.16.0.0/12") || inCidr(ip, "192.168.0.0/16");
    }

    /** Endereco roteavel na internet (publico) - oposto de privado, desconsiderando invalidos. */
    public static boolean isExternal(String ip) {
        return isValid(ip) && !isPrivate(ip) && !inCidr(ip, "127.0.0.0/8");
    }
}
