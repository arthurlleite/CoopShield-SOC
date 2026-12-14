package com.coopshield.soc.logaudit.application;

import com.coopshield.soc.logaudit.domain.model.AuditDataset;

import java.util.List;

/**
 * Porta de leitura: converte fontes brutas (formatos heterogeneos) em um
 * {@link AuditDataset} normalizado.
 */
public interface LogDatasetReader {

    AuditDataset read(List<LogSource> sources);
}
