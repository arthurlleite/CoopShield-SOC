package com.coopshield.soc.logaudit.infrastructure.parsing;

import com.coopshield.soc.logaudit.domain.model.Asset;

import java.util.Locale;

/**
 * Inventario de ativos (exportacao de CMDB) em CSV com cabecalho fixo:
 * {@code asset_id,hostname,mac,ip,vlan,owner,criticality}.
 */
final class AssetInventoryCsvParser {

    static final String HEADER = "asset_id,hostname,mac,ip,vlan,owner,criticality";

    boolean isInventory(String sourceName, String firstLine) {
        return firstLine != null && firstLine.trim().toLowerCase(Locale.ROOT).startsWith("asset_id,");
    }

    Asset parse(String line) {
        String[] cols = line.split(",", -1);
        if (cols.length != 7) {
            throw new LineParseException("inventario: esperado 7 colunas (" + HEADER + ")");
        }
        int criticality;
        try {
            criticality = Integer.parseInt(cols[6].trim());
        } catch (NumberFormatException e) {
            throw new LineParseException("inventario: criticidade nao numerica");
        }
        if (criticality < 1 || criticality > 5) {
            throw new LineParseException("inventario: criticidade fora de 1-5");
        }
        Integer vlan = cols[4].isBlank() ? null : Integer.valueOf(cols[4].trim());
        return new Asset(cols[0].trim(), cols[1].trim(), blankToNull(cols[2]) == null ? null
                : cols[2].trim().toLowerCase(Locale.ROOT), blankToNull(cols[3]), vlan, cols[5].trim(), criticality);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
