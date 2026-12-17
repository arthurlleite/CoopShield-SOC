<div align="center">

<img src="docs/assets/banner.svg" alt="CoopShield SOC: monitoramento de segurança e gestão de risco cibernético" width="100%">

<br>

[![CI](https://github.com/arthurlleite/CoopShield-SOC/actions/workflows/ci.yml/badge.svg)](https://github.com/arthurlleite/CoopShield-SOC/actions/workflows/ci.yml)
[![Security](https://github.com/arthurlleite/CoopShield-SOC/actions/workflows/security.yml/badge.svg)](https://github.com/arthurlleite/CoopShield-SOC/actions/workflows/security.yml)
[![CodeQL](https://github.com/arthurlleite/CoopShield-SOC/actions/workflows/codeql.yml/badge.svg)](https://github.com/arthurlleite/CoopShield-SOC/actions/workflows/codeql.yml)
[![GitHub Pages](https://github.com/arthurlleite/CoopShield-SOC/actions/workflows/pages.yml/badge.svg)](https://arthurlleite.github.io/CoopShield-SOC/)
![Java 21](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot 3.5](https://img.shields.io/badge/Spring_Boot-3.5-6DB33F?logo=springboot&logoColor=white)
![React 19](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)
![Apache Kafka](https://img.shields.io/badge/Apache_Kafka-3.9-231F20?logo=apachekafka&logoColor=white)
![MongoDB](https://img.shields.io/badge/MongoDB-7-47A248?logo=mongodb&logoColor=white)
![OpenTelemetry](https://img.shields.io/badge/OpenTelemetry-traces-425CC7?logo=opentelemetry&logoColor=white)
[![Licença MIT](https://img.shields.io/badge/licença-MIT-blue.svg)](LICENSE)

[Demonstração online](https://arthurlleite.github.io/CoopShield-SOC/) ·
[Relatório de auditoria de exemplo](samples/log-audit/report/report.md) ·
[Documentação de GRC](docs/grc/README.md) ·
[Decisões de arquitetura](docs/adr/)

</div>

---

O **CoopShield SOC** é uma plataforma de monitoramento de segurança e gestão de risco
cibernético para uma instituição financeira fictícia. Ela cobre o ciclo completo de um centro
de operações de segurança (SOC): coleta e normalização de eventos, detecção baseada em regras,
pontuação de risco explicável, triagem de alertas, resposta a incidentes guiada por playbooks,
proteção de dados pessoais e relatórios de auditoria para a gestão de riscos.

> [!NOTE]
> Projeto independente, educacional e de portfólio, sem vínculo com instituições financeiras
> ou empresas reais. Todos os dados, usuários, endereços IP e incidentes são sintéticos
> (IPs externos da RFC 5737 e endereços MAC localmente administrados).

## Visão geral

| Capacidade | Descrição |
|---|---|
| **Pipeline de eventos** | Ingestão por Apache Kafka, normalização em modelo único, idempotência e fila de mensagens com falha (*dead-letter*) |
| **Detecção** | 15 regras declarativas em YAML, cada uma com limite, janela de tempo, evidências e técnica MITRE ATT&CK |
| **Risco** | Pontuação determinística de 0 a 100 composta por fatores explícitos (severidade, tática, volume, recorrência) |
| **Operação do SOC** | Alertas com prioridade P1 a P4, incidentes no ciclo de vida do NIST SP 800-61, 7 playbooks e métricas MTTD, MTTA e MTTR |
| **Proteção de dados** | Classificação de dados pessoais, tokenização HMAC-SHA256, cofre AES-256-GCM e destokenização com justificativa e auditoria (LGPD) |
| **Auditoria de logs** | 14 detectores sobre logs de firewall, DHCP, VPN/AD, NetFlow e inventário, com matriz de risco 5×5, KRIs e plano de ação 5W2H |
| **Controle de acesso** | Autenticação JWT com renovação de sessão, seis perfis (RBAC), bloqueio por tentativas e trilha de auditoria imutável |
| **Observabilidade** | Métricas Prometheus, painel Grafana provisionado, rastreamento OpenTelemetry e logs estruturados em ECS |
| **Segurança da cadeia de software** | CodeQL, gitleaks, Trivy, SBOM CycloneDX, revisão de dependências e metas de cobertura de testes no CI |

## Motivação

O projeto parte de problemas observados na prática, em trabalhos, projetos e estágios:

- **Fragilidades de segurança não tratadas.** Serviços expostos, senhas fracas, redes sem
  segmentação e permissões sem revisão periódica. Os detectores convertem essas condições em
  achados com evidência, nível de risco e responsável.
- **Processos manuais.** Auditorias conduzidas à mão, logs copiados para planilhas e relatórios
  refeitos a cada ciclo. A auditoria é executada por agendamento, API ou linha de comando e gera
  relatórios em HTML, Markdown, JSON, CSV e NDJSON.
- **Ausência de medição.** Logs coletados e não analisados, indicadores sem limites definidos e
  decisões de risco sem base quantitativa. O projeto define 10 KRIs com limites versionados,
  matriz de probabilidade e impacto e trilha de auditoria.

## Fluxo de um evento

O exemplo abaixo acompanha o cenário "conta possivelmente comprometida" do simulador:

```mermaid
flowchart LR
    SIM[Simulador<br/>5 falhas de login<br/>e 1 sucesso] -->|security.raw-events| NORM[Normalização<br/>modelo único e<br/>tokenização]
    NORM -->|security.normalized-events| DET[Detecção<br/>RULE-001<br/>força bruta]
    DET -->|security.detection-alerts| RISK[Risco<br/>pontuação 62<br/>prioridade P2]
    RISK -->|security.risk-scores| ALERT[Alerta<br/>triagem pelo<br/>analista]
    ALERT --> INC[Incidente<br/>ciclo NIST e<br/>playbook]
```

Cada etapa é um módulo independente que consome um tópico Kafka e publica no seguinte. O
`correlationId` acompanha o evento do início ao fim, e cada alerta registra a regra acionada, as
evidências e os fatores que compõem a pontuação de risco.

## Telas

Todas as telas abaixo funcionam na demonstração online, sem backend: os dados são sintéticos e
processados no navegador com as mesmas regras do servidor.

<table>
<tr>
<td width="50%"><a href="https://arthurlleite.github.io/CoopShield-SOC/"><img src="docs/assets/screenshots/home.jpg" alt="Página inicial com globo 3D de origens e destinos de ataques"></a><p align="center"><sub><b>Visão geral</b>: origens e destinos de ataques reais em um globo 3D</sub></p></td>
<td width="50%"><a href="https://arthurlleite.github.io/CoopShield-SOC/#/soc"><img src="docs/assets/screenshots/soc.jpg" alt="Painel do SOC com alertas ativos, incidentes abertos e tempos de resposta"></a><p align="center"><sub><b>Painel do SOC</b>: alertas ativos, incidentes abertos, MTTD, MTTA e MTTR</sub></p></td>
</tr>
<tr>
<td width="50%"><a href="https://arthurlleite.github.io/CoopShield-SOC/#/soc/alertas"><img src="docs/assets/screenshots/alertas.jpg" alt="Detalhe de um alerta com a pontuação de risco decomposta em fatores"></a><p align="center"><sub><b>Triagem de alertas</b>: pontuação de risco explicada fator a fator, com técnica MITRE e evidências</sub></p></td>
<td width="50%"><a href="https://arthurlleite.github.io/CoopShield-SOC/#/soc/incidentes"><img src="docs/assets/screenshots/incidente.jpg" alt="Incidente em investigação com ciclo de vida, playbook e linha do tempo"></a><p align="center"><sub><b>Resposta a incidentes</b>: ciclo de vida do NIST, playbook recomendado e trilha de auditoria</sub></p></td>
</tr>
<tr>
<td width="50%"><a href="https://arthurlleite.github.io/CoopShield-SOC/#/laboratorio"><img src="docs/assets/screenshots/laboratorio.jpg" alt="Laboratório executando um cenário de ataque pelo pipeline"></a><p align="center"><sub><b>Laboratório</b>: um cenário de ataque percorrendo eventos, detecções, risco e alertas</sub></p></td>
<td width="50%"><a href="https://arthurlleite.github.io/CoopShield-SOC/#/protecao-de-dados"><img src="docs/assets/screenshots/protecao-de-dados.jpg" alt="Classificação e mascaramento de campos sensíveis"></a><p align="center"><sub><b>Proteção de dados</b>: classificação LGPD e mascaramento antes do Kafka e do MongoDB</sub></p></td>
</tr>
<tr>
<td width="50%"><a href="https://arthurlleite.github.io/CoopShield-SOC/#/auditoria"><img src="docs/assets/screenshots/auditoria.jpg" alt="Relatório interativo com risco global e matriz de risco"></a><p align="center"><sub><b>Relatório de auditoria</b>: risco global, matriz P×I, achados e evidências</sub></p></td>
<td width="50%"><a href="https://arthurlleite.github.io/CoopShield-SOC/#/risco"><img src="docs/assets/screenshots/kris.jpg" alt="Indicadores-chave de risco com limites âmbar e vermelho"></a><p align="center"><sub><b>KRIs</b>: valor atual, limites âmbar e vermelho e controle ISO associado</sub></p></td>
</tr>
<tr>
<td width="50%"><a href="https://arthurlleite.github.io/CoopShield-SOC/#/ataque"><img src="docs/assets/screenshots/ataque.jpg" alt="Anatomia do ataque pela Cyber Kill Chain"></a><p align="center"><sub><b>Anatomia do ataque</b>: Cyber Kill Chain e MITRE ATT&CK reconstruídos a partir dos logs</sub></p></td>
<td width="50%"><a href="https://arthurlleite.github.io/CoopShield-SOC/#/arquitetura"><img src="docs/assets/screenshots/arquitetura.jpg" alt="Topologia de rede 3D com VLANs e fluxo do ataque"></a><p align="center"><sub><b>Topologia de rede</b>: VLANs, DMZ, VPN e o caminho do ataque</sub></p></td>
</tr>
<tr>
<td colspan="2" align="center"><img src="docs/assets/screenshots/mobile.jpg" alt="Interface em um celular" width="260"><p align="center"><sub><b>Layout responsivo</b>: do celular ao monitor ultrawide</sub></p></td>
</tr>
</table>

## Auditoria automatizada de logs

A linha de comando audita os logs de exemplo e encerra com código `2` quando há risco alto ou
crítico, o que permite usá-la como etapa de bloqueio em um pipeline:

<p align="center"><img src="docs/assets/terminal.svg" alt="Saída real (resumida) da CLI de auditoria" width="90%"></p>

Os formatos de entrada são convertidos para o **Elastic Common Schema (ECS)**, o que permite
correlacionar uma falha de login na VPN com o endereço MAC que recebeu o IP no DHCP e com o
fluxo que saiu pelo firewall.

| Pergunta | Campo | Exemplo do cenário |
|---|---|---|
| Quando? | `@timestamp` | `2026-12-10T02:31:40-03:00` |
| Quem? | `user.name` · `user.id` | `fernanda.lima` · `u-1001` |
| De onde, na rede? | `source.ip:port` · `source.mac` · VLAN | `203.0.113.66:58268` · `02:77:aa:00:66:01` |
| De onde, geograficamente? | `geo` (GeoIP) | Amsterdam / NL |
| Para onde e por qual protocolo? | `destination.ip:port` · `network.transport` · flags TCP | `172.16.50.5:443` · TCP |
| Em qual sessão? | `session.id` | `vpn-d1be7182` |
| Onde está a evidência? | arquivo e linha | `auth.jsonl:25` |

**Fontes suportadas:** syslog netfilter/iptables, ISC dhcpd, ECS JSON Lines (VPN/AD e NetFlow) e
CSV de inventário (CMDB).

<details>
<summary><b>Detectores da auditoria de logs</b> (técnica MITRE ATT&CK, controle ISO/IEC 27001 e falsos positivos documentados)</summary>

| ID | Detector | Condição | ATT&CK | ISO 27001 |
|---|---|---|---|---|
| LA-001 | Força bruta | 5 ou mais falhas na mesma conta em 10 min, seguidas de sucesso | T1110.001 | A.8.5 |
| LA-002 | Password spraying | Mesmo IP testando 5 ou mais contas em 30 min | T1110.003 | A.5.17 |
| LA-003 | Varredura de portas | 10 ou mais portas distintas em 5 min | T1046 | A.8.8 |
| LA-004 | Serviço administrativo exposto | RDP, SSH, SMB ou WinRM aceito a partir da internet | T1133 | A.8.20 |
| LA-005 | Viagem impossível | Logins que exigiriam deslocamento acima de 900 km/h | T1078 | A.8.5 |
| LA-006 | Acesso fora do horário | Sucesso fora do intervalo 07h–20h ou em fim de semana | T1078 | A.8.16 |
| LA-007 | Mudança de privilégio | Concessão sem mudança aprovada | T1098 | A.8.2 |
| LA-008 | Adulteração de logs | Trilha de auditoria limpa ou desativada | T1070.001 | A.8.15 |
| LA-009 | Conflito IP × MAC | Mesmo IP com MACs diferentes (ARP spoofing) | T1557.002 | A.8.20 |
| LA-010 | Dispositivo desconhecido | MAC com IP atribuído por DHCP e ausente da CMDB | T1200 | A.5.9 |
| LA-011 | Falha de segregação | VLAN não confiável alcançando a rede interna | T1599 | A.8.22 |
| LA-012 | Movimentação lateral | Um host abrindo SMB ou RDP para 5 ou mais hosts | T1021.002 | A.8.22 |
| LA-013 | Exfiltração | 500 MB ou mais enviados a destino externo | T1048 | A.8.12 |
| LA-014 | Qualidade da coleta | Linhas ilegíveis, truncadas ou sem fuso horário | T1562.006 | A.8.15 |

</details>

As 15 regras do pipeline em tempo real (`RULE-001` a `RULE-015`) estão descritas no
[catálogo de regras de detecção](docs/detection-rules/catalog.md).

## Gestão de risco cibernético

O módulo de auditoria aplica de forma automatizada o processo de gestão de riscos da ISO/IEC 27005:

```mermaid
flowchart LR
    A[Coleta<br/>firewall · DHCP · VPN · NetFlow · CMDB] --> B[Normalização<br/>ECS]
    B --> C[Detecção<br/>14 detectores e correlação<br/>por IP, usuário, MAC, tempo e local]
    C --> D[Avaliação<br/>matriz 5×5<br/>probabilidade × impacto]
    D --> E[Monitoramento<br/>10 KRIs com limites<br/>de atenção e alerta]
    E --> F[Tratamento<br/>plano 5W2H com prazos<br/>de 24 h, 7, 30 e 90 dias]
    F --> G[Comunicação<br/>relatório HTML, MD,<br/>JSON, CSV e NDJSON]
    G -. ciclo periódico .-> A
```

| Atividade de risco cibernético | Como o projeto apoia |
|---|---|
| Auditorias periódicas | Execução agendada (caixa de entrada, relatório e arquivamento) e [programa de auditoria](docs/grc/audit-program.md) com ciclos diário, mensal, trimestral e anual |
| Monitoramento de riscos | Detecção contínua sobre os logs e [registro de riscos](docs/grc/risk-register.md) reavaliado a cada ciclo |
| Identificação de riscos e cenários de incidente | Matriz de probabilidade e impacto, [cenários de incidente](docs/grc/risk-register.md#cenários-de-incidente) e [anatomia do ataque](docs/grc/attack-anatomy.md) pela Cyber Kill Chain |
| Indicadores | [Catálogo de KRIs](docs/grc/kri-catalog.md) com fórmula, fonte e limites, e série histórica no MongoDB |
| Relatórios para a gestão | Sumário executivo, relatório HTML, planilha CSV e [interface web](https://arthurlleite.github.io/CoopShield-SOC/) |
| Planos de ação | Plano 5W2H por achado, com responsável, prazo e custo estimado |
| Normas e regulação | [ISO/IEC 27001, 27002 e 27032](docs/grc/iso-mapping.md), NIST CSF 2.0, MITRE ATT&CK, [Resolução CMN 4.893/2021 e LGPD](docs/grc/regulatory-context.md) |
| Arquitetura de rede | [Rede de referência](docs/grc/network-architecture.md) com TCP/IP, LAN, WAN, VLAN, DMZ, VPN e enlaces redundantes |

## Arquitetura

Monólito modular orientado a eventos, em Java 21 e Spring Boot 3.5, com arquitetura hexagonal e
módulos de fronteiras explícitas: nenhum módulo acessa as coleções de outro. A interface web, em
React 19 e Three.js, opera em dois modos com o mesmo código. Em **demonstração**, publicada no
GitHub Pages, um motor no navegador reproduz as regras, a pontuação de risco e as máquinas de
estado do backend sobre dados sintéticos. Em **produção local**, conecta-se à API
([detalhes](frontend/README.md#modos-e-conexão-com-o-backend)).

```mermaid
flowchart TB
    subgraph Fontes
        SIM[Simulador]
        LOGS[Logs de rede<br/>firewall · DHCP · VPN · NetFlow · CMDB]
    end
    subgraph Backend["Backend · Spring Boot · arquitetura hexagonal"]
        ING[eventingestion] -->|Kafka| NORM[eventnormalization]
        NORM -->|Kafka| DET[detection]
        DET -->|Kafka| RISK[risk]
        RISK -->|Kafka| ALERT[alert]
        ALERT --> INC[incident · playbook]
        DP[dataprotection<br/>tokenização · cofre]
        LA[logaudit<br/>detectores · KRIs · relatórios]
        IAM[identity · accesscontrol<br/>JWT · RBAC]
        AUD[audit<br/>trilha imutável]
        OBS[observability<br/>métricas · traces]
    end
    DB[(MongoDB)]
    UI[Interface web<br/>React · Three.js]
    MON[Prometheus · Grafana · Jaeger]
    SIM --> ING
    LOGS --> LA
    NORM --- DP
    Backend --> DB
    UI -->|API REST| Backend
    OBS --> MON
```

Documentação detalhada em [docs/architecture/overview.md](docs/architecture/overview.md) e nos
[19 registros de decisão de arquitetura (ADRs)](docs/adr/).

## Tecnologias

| Camada | Tecnologias |
|---|---|
| Backend | Java 21 · Spring Boot 3.5 · Spring Security com JWT · Spring Data MongoDB · Spring for Apache Kafka · OpenAPI |
| Dados e eventos | Apache Kafka · MongoDB · Elastic Common Schema · NDJSON para SIEM |
| Segurança | MITRE ATT&CK · RBAC · tokenização e cifragem AES-256-GCM · CSP · neutralização de *CSV injection* · STRIDE |
| Interface | React 19 · TypeScript 6 · Vite 8 · Three.js · React Three Fiber · Lucide |
| Observabilidade | Micrometer · Prometheus · Grafana · OpenTelemetry · Jaeger · logs estruturados ECS |
| Qualidade | JUnit 5 · AssertJ · Mockito · Testcontainers · JaCoCo · Vitest · Testing Library · Playwright · k6 · oxlint |
| DevSecOps | GitHub Actions · CodeQL · gitleaks · Trivy · SBOM CycloneDX · dependency review · Dependabot · Docker Compose |

## Execução

<details open>
<summary><b>Auditoria de logs pela linha de comando</b> (requer Java 21 e Maven)</summary>

```bash
cd backend
mvn -q -pl logaudit -am install -DskipTests
CP="logaudit/target/classes:$(mvn -q -pl logaudit dependency:build-classpath -Dmdep.outputFile=/dev/stdout)"

# Cenário sintético completo
java -cp "$CP" com.coopshield.soc.logaudit.infrastructure.cli.LogAuditCli --sample --output ./auditoria

# Logs próprios (netfilter, dhcpd, ECS JSON Lines, CSV de inventário)
java -cp "$CP" com.coopshield.soc.logaudit.infrastructure.cli.LogAuditCli --input /var/log/coleta --output ./auditoria
```

</details>

<details>
<summary><b>Plataforma completa com Docker Compose</b></summary>

```bash
cd infrastructure && cp .env.example .env && docker compose up --build
```

| Serviço | Endereço |
|---|---|
| Interface web | `http://localhost:8081` |
| API e documentação OpenAPI | `http://localhost:8080/swagger-ui.html` |
| Grafana | `http://localhost:3000` |
| Prometheus | `http://localhost:9090` |
| Jaeger | `http://localhost:16686` |

Com a plataforma em execução, acesse `http://localhost:8081/#/entrar` e autentique-se com um dos
usuários sintéticos documentados no [README do backend](backend/README.md) para operar o SOC
com dados reais da API.

</details>

<details>
<summary><b>API e interface em modo de desenvolvimento</b></summary>

```bash
# API (requer MongoDB e Kafka; ver backend/README.md)
cd backend && mvn spring-boot:run -pl app -am -Dspring-boot.run.profiles=local

# Interface web em http://localhost:5173 (Node 22 ou superior)
cd frontend && npm install && npm run dev
```

No perfil `local`, arquivos copiados para `./data/log-audit/inbox` são auditados a cada 15
minutos. O acesso aos relatórios é restrito aos perfis `AUDITOR` e `SOC_MANAGER`.

</details>

## Situação

Todas as fases do [roadmap](docs/roadmap.md) estão concluídas.

| Fase | Escopo | Situação |
|---|---|---|
| 0 | Arquitetura e documentação inicial | Concluída |
| 1 | Estrutura do backend e da interface | Concluída |
| 2 | Autenticação e autorização | Concluída |
| 3 | Persistência em MongoDB e modelos de domínio | Concluída |
| 4 | Ingestão de eventos com Kafka | Concluída |
| 5 | Simulador e dados sintéticos | Concluída |
| 6 | Motor de detecção | Concluída |
| 7 | Motor de risco | Concluída |
| 8 | Alertas, incidentes e playbooks | Concluída |
| 9 | Proteção de dados | Concluída |
| 10 | Painel do SOC e laboratório | Concluída |
| 11 | Observabilidade | Concluída |
| 12 | Testes e DevSecOps | Concluída |
| 13 | Publicação e modo demonstração | Concluída |
| 14 | Documentação, validação e entrega | Concluída |
| Adicional | Auditoria automatizada de logs e documentação de GRC | Concluída |

As limitações conhecidas estão registradas no [README do backend](backend/README.md#limitações-conhecidas).

## Documentação

| Produto e arquitetura | Risco e conformidade | Engenharia |
|---|---|---|
| [Visão do produto](docs/product/vision.md) | [GRC: visão geral](docs/grc/README.md) | [Decisões de arquitetura](docs/adr/) |
| [Personas e casos de uso](docs/product/personas-use-cases.md) | [Registro de riscos](docs/grc/risk-register.md) | [Backend](backend/README.md) |
| [Arquitetura](docs/architecture/overview.md) | [Catálogo de KRIs](docs/grc/kri-catalog.md) | [Interface web](frontend/README.md) |
| [Perfis e permissões](docs/architecture/roles-permissions.md) | [Mapeamento ISO](docs/grc/iso-mapping.md) | [Catálogo de eventos](docs/event-catalog/events.md) |
| [Modelo de ameaças (STRIDE)](docs/threat-model/stride.md) | [Programa de auditoria](docs/grc/audit-program.md) | [Regras de detecção](docs/detection-rules/catalog.md) |
| [Riscos técnicos](docs/architecture/technical-risks.md) | [Anatomia do ataque](docs/grc/attack-anatomy.md) | [Testes e DevSecOps](docs/devsecops.md) |
| [Estrutura do repositório](docs/architecture/repository-structure.md) | [Contexto regulatório](docs/grc/regulatory-context.md) | [Política de segurança](SECURITY.md) |
| | | [Guia de contribuição](CONTRIBUTING.md) |

## Independência e dados sintéticos

Este projeto não possui vínculo com bancos, cooperativas, empresas de segurança ou instituições
financeiras. Não utiliza logotipos, identidade visual proprietária, nomes de clientes ou de
funcionários, dados bancários nem qualquer informação confidencial.

---

<div align="center">

Desenvolvido por **Arthur Carvalho Leite** · Licença [MIT](LICENSE)

</div>
