# Contexto Regulatório

> Resumo educacional, **não é parecer jurídico**. Confira sempre o texto vigente das
> normas nos sites oficiais (Banco Central do Brasil e ANPD), porque elas são alteradas
> com frequência.

Instituições do sistema financeiro, inclusive cooperativas de crédito, operam sob
regulação específica de segurança cibernética, além da LGPD. O CoopShield SOC não
"cumpre" nenhuma norma por si só, mas automatiza a geração de **evidências** que
um programa de conformidade precisa ter.

## Resolução CMN nº 4.893/2021 — política de segurança cibernética

Dispõe sobre a política de segurança cibernética e os requisitos para contratação de
processamento e armazenamento de dados e de computação em nuvem pelas instituições
autorizadas a funcionar pelo Banco Central. Pontos centrais e como o projeto se
relaciona:

| Exigência (resumo) | Como o projeto apoia |
|---|---|
| Política de segurança cibernética com objetivos, procedimentos e controles (autenticação, prevenção e detecção de intrusão, prevenção de vazamento, rastreabilidade, segmentação, backup, entre outros) | Detectores cobrindo autenticação, intrusão, vazamento, segmentação e integridade de logs; [mapeamento ISO](iso-mapping.md) |
| Classificação de dados e avaliação de relevância de incidentes | Matriz P × I com critérios de impacto que incluem dados pessoais e serviços críticos ([registro de riscos](risk-register.md)) |
| Mecanismos de rastreabilidade das informações | Evidência por achado com origem `arquivo:linha`; trilha de auditoria imutável na plataforma |
| Plano de ação e de resposta a incidentes | Plano 5W2H gerado automaticamente com prazos por nível |
| Registro, análise de causa e impacto e controle dos efeitos de incidentes relevantes | Relatório com linha do tempo, Kill Chain e correlação entre eventos; persistência histórica |
| Relatório anual sobre a implementação do plano de ação e de resposta a incidentes, apresentado ao comitê de risco/conselho | Série histórica de KRIs e relatórios; sumário executivo pronto |
| Comunicação tempestiva de incidentes relevantes ao Banco Central | Classificação crítica + recomendação de tratar como incidente; dados do relatório sustentam a comunicação |
| Testes e cenários de incidentes considerados nos testes de continuidade | [Cenários de incidente](risk-register.md#cenários-de-incidente) usados em exercícios de mesa |

Instituições de pagamento têm regra equivalente editada pelo Banco Central
(Resolução BCB nº 85/2021).

## LGPD — Lei nº 13.709/2018

| Dispositivo | Tema | Relação com o projeto |
|---|---|---|
| Art. 6º, VII e VIII | Princípios da segurança e da prevenção | Detecção precoce de ataque de credenciais e exfiltração |
| Art. 46 | Medidas de segurança técnicas e administrativas | Controles mapeados, KRIs e auditoria periódica |
| Art. 48 | Comunicação de incidente de segurança à ANPD e ao titular | O detector de exfiltração (LA-013) aponta o volume, o destino e a origem, que são insumos para avaliar o risco ou dano relevante |
| Art. 50 | Boas práticas e governança | Programa de auditoria, registro de riscos e papéis definidos |
| Resolução CD/ANPD nº 15/2024 | Regulamento de comunicação de incidente de segurança | Prazos e conteúdo mínimo da comunicação; o relatório fornece linha do tempo, dados afetados e medidas adotadas |

### Privacidade no próprio projeto

- **Dados 100 % sintéticos** ([ADR-010](../adr/ADR-010-dados-sinteticos.md)):
  endereços de documentação (RFC 5737), RFC 1918 e MACs localmente administrados.
- **Minimização:** o relatório guarda até 25 evidências por achado, não o log inteiro.
- **Tokenização e mascaramento** de dados sensíveis na ingestão
  ([ADR-004](../adr/ADR-004-tokenizacao.md)).
- **Acesso restrito:** auditorias de log só para `AUDITOR` e `SOC_MANAGER`.

## Outras referências úteis

- **ISO/IEC 27001, 27002, 27005 e 27032** — ver [mapeamento](iso-mapping.md).
- **NIST Cybersecurity Framework 2.0** — referência cruzada em cada achado.
- **MITRE ATT&CK** — técnica associada a cada detector.
- **CIS Critical Security Controls v8** — inventário de ativos (CIS 1), gestão de
  logs (CIS 8) e monitoramento de rede (CIS 13) dialogam com LA-010, LA-008/014 e
  LA-003/011/012.
