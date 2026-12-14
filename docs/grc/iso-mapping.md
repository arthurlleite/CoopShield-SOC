# Mapeamento ISO/IEC 27001, 27002 e 27032

Como o CoopShield SOC se relaciona com as normas da família ISO/IEC 27000. O projeto
não é certificado e não substitui uma implementação de SGSI. O mapeamento mostra
**quais controles o projeto implementa, monitora ou gera evidência para**.

## Como as normas se encaixam

| Norma | Papel | Uso no projeto |
|---|---|---|
| **ISO/IEC 27001:2022** | Requisitos do SGSI (cláusulas 4–10) e Anexo A com 93 controles | Estrutura do ciclo de risco, auditoria interna (9.2), monitoramento e medição (9.1), melhoria (10) |
| **ISO/IEC 27002:2022** | Diretrizes de implementação dos 93 controles, em 4 temas (organizacionais, pessoas, físicos, tecnológicos) | Cada detector e KRI aponta o controle 27002 que monitora |
| **ISO/IEC 27032:2023** | Diretrizes de segurança na internet / cibersegurança, cobrindo ameaças e controles para ambientes conectados | Foco do módulo de logs em ameaças vindas da internet: varredura, serviços expostos, ataque de credenciais, exfiltração |
| ISO/IEC 27005:2022 | Gestão de riscos de segurança da informação | Matriz 5×5, níveis e critérios de aceitação |
| ISO/IEC 27035 | Gestão de incidentes | Cenários de incidente, plano de ação e preservação de evidências |

## ISO/IEC 27001:2022 — cláusulas

| Cláusula | Requisito | Evidência gerada pelo projeto |
|---|---|---|
| 6.1.2 | Processo de avaliação de riscos | [Registro de riscos](risk-register.md) com critérios de P × I e aceitação |
| 6.1.3 | Tratamento de riscos | Plano 5W2H gerado por achado, com responsável e prazo |
| 8.2 / 8.3 | Avaliação e tratamento executados | Relatório de auditoria de logs por ciclo, persistido e versionado |
| 9.1 | Monitoramento, medição, análise e avaliação | [10 KRIs](kri-catalog.md) com limites e série histórica |
| 9.2 | Auditoria interna | [Programa de auditoria periódica](audit-program.md) e job agendado |
| 9.3 | Análise crítica pela direção | Sumário executivo do relatório (nível global, top riscos, KRIs vermelhos) |
| 10.2 | Não conformidade e ação corretiva | Itens do plano de ação acompanhados até o fechamento |

## Anexo A / ISO/IEC 27002:2022 — controles cobertos

Legenda: **D** = detectado automaticamente nos logs · **M** = medido por KRI ·
**I** = implementado na própria plataforma · **E** = gera evidência de auditoria.

| Controle | Nome | Cobertura | Onde |
|---|---|:-:|---|
| 5.7 | Inteligência de ameaças | M | KRI-10; mapeamento ATT&CK de cada achado |
| 5.9 | Inventário de informações e outros ativos associados | D M | LA-009, LA-010, KRI-05 (DHCP × CMDB) |
| 5.14 | Transferência de informações | D | LA-013 |
| 5.15 | Controle de acesso | D I | LA-006; RBAC com JWT na API |
| 5.17 | Informações de autenticação | D M | LA-001, LA-002, LA-005, KRI-02, KRI-03 |
| 5.18 | Direitos de acesso | D | LA-007 |
| 5.24 | Planejamento e preparação da gestão de incidentes | D E | LA-013; cenários de incidente |
| 5.28 | Coleta de evidências | E I | Evidências por achado com referência à linha original (`arquivo:linha`) |
| 5.34 | Privacidade e proteção de DPI | I | Tokenização/mascaramento ([ADR-004](../adr/ADR-004-tokenizacao.md)); dados sintéticos |
| 8.1 | Dispositivos endpoint do usuário | D | LA-010 |
| 8.2 | Direitos de acesso privilegiado | D | LA-006, LA-007 |
| 8.5 | Autenticação segura | D M | LA-001, LA-002, LA-005, KRI-01 |
| 8.8 | Gestão de vulnerabilidades técnicas | D | LA-003 |
| 8.12 | Prevenção de vazamento de dados | D M | LA-013, KRI-07 |
| 8.15 | Registro de logs | D M I | LA-008, LA-014, KRI-09; trilha de auditoria própria (`backend/audit`) |
| 8.16 | Atividades de monitoramento | D M | Todos os detectores; KRI-06 |
| 8.17 | Sincronização do relógio | D | LA-014 (timestamps sem fuso / fora de ordem) |
| 8.20 | Segurança de redes | D M | LA-002, LA-003, LA-004, LA-009, LA-011, LA-012, KRI-04, KRI-08 |
| 8.21 | Segurança dos serviços de rede | D | LA-004, LA-011 |
| 8.22 | Segregação de redes | D | LA-004, LA-009, LA-011, LA-012 |
| 8.25–8.29 | Desenvolvimento seguro e testes | I | Pipeline CI, testes automatizados, CodeQL/SBOM no roadmap |
| 8.32 | Gestão de mudanças | D | LA-007 (privilégio concedido sem mudança) |

O relatório gerado inclui a seção **"Cobertura de controles ISO/IEC 27001:2022"**, que
lista, para cada controle tocado, quantos achados foram abertos e o maior nível de
risco associado. É um insumo direto para a auditoria interna.

## ISO/IEC 27032 — temas de cibersegurança

| Tema da 27032 | Ameaça típica na internet | Como o projeto trata |
|---|---|---|
| Proteção do perímetro e serviços expostos | Varredura, exploração de serviço publicado | LA-003, LA-004, KRI-04 |
| Controle de acesso e identidade online | Credential stuffing, spraying, sequestro de sessão | LA-001, LA-002, LA-005 |
| Prevenção de vazamento | Exfiltração para infraestrutura externa | LA-013, KRI-07 |
| Gestão de incidentes de cibersegurança | Intrusão encadeada | Cenários, Kill Chain, plano de ação |
| Monitoramento e compartilhamento de informações | Detecção tardia | Exportação em ECS/NDJSON para SIEM; MITRE ATT&CK |
| Proteção de endpoints e da rede interna | Dispositivo intruso, AiTM | LA-009, LA-010, LA-011 |

## NIST CSF 2.0 (referência cruzada)

Cada achado também traz as subcategorias do NIST Cybersecurity Framework 2.0, por
exemplo `DE.CM-01` (monitoramento de redes), `PR.AA-03` (autenticação), `ID.AM-01`
(inventário de hardware) e `PR.PS-04` (geração de logs). Isso facilita reportar
para organizações que usam o CSF como linguagem comum, inclusive a nova função
**GOVERN (GV)**.
