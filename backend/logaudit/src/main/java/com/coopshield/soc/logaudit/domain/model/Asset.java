package com.coopshield.soc.logaudit.domain.model;

/**
 * Ativo do inventario (CMDB) usado como linha de base da auditoria: todo MAC
 * observado nos logs e confrontado com esta lista (ISO/IEC 27001:2022 A.5.9).
 *
 * @param assetId     identificador do ativo
 * @param hostname    nome do host
 * @param mac         endereco MAC registrado (minusculo)
 * @param ip          IP fixo ou reservado, quando houver
 * @param vlanId      VLAN onde o ativo deve operar
 * @param owner       area responsavel
 * @param criticality criticidade de negocio (1 a 5), usada como impacto
 */
public record Asset(String assetId, String hostname, String mac, String ip, Integer vlanId, String owner,
                    int criticality) {
}
