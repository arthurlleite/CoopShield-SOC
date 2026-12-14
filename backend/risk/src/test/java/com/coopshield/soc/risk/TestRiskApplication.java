package com.coopshield.soc.risk;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Configuracao minima de bootstrap para os testes {@code @SpringBootTest}
 * deste modulo - ver com.coopshield.soc.detection.TestDetectionApplication
 * para a mesma justificativa. Este modulo nao depende de nenhum outro modulo
 * de dominio, entao o component scan padrao (apenas este pacote) e
 * suficiente.
 */
@SpringBootApplication
class TestRiskApplication {
}
