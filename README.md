<div align="center">

<img src="docs/assets/banner.svg" alt="CoopShield SOC: logs viram risco medido" width="100%">

<br>

[![CI](https://github.com/arthurlleite/CoopShield-SOC/actions/workflows/ci.yml/badge.svg)](https://github.com/arthurlleite/CoopShield-SOC/actions/workflows/ci.yml)
[![Security](https://github.com/arthurlleite/CoopShield-SOC/actions/workflows/security.yml/badge.svg)](https://github.com/arthurlleite/CoopShield-SOC/actions/workflows/security.yml)
[![CodeQL](https://github.com/arthurlleite/CoopShield-SOC/actions/workflows/codeql.yml/badge.svg)](https://github.com/arthurlleite/CoopShield-SOC/actions/workflows/codeql.yml)
[![GitHub Pages](https://github.com/arthurlleite/CoopShield-SOC/actions/workflows/pages.yml/badge.svg)](https://arthurlleite.github.io/CoopShield-SOC/)
![Java 21](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot 3.5](https://img.shields.io/badge/Spring_Boot-3.5-6DB33F?logo=springboot&logoColor=white)
![React 19](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)
![Three.js](https://img.shields.io/badge/Three.js-r187-000000?logo=threedotjs&logoColor=white)
![Kafka](https://img.shields.io/badge/Apache_Kafka-events-231F20?logo=apachekafka&logoColor=white)
![MongoDB](https://img.shields.io/badge/MongoDB-7-47A248?logo=mongodb&logoColor=white)
[![License: MIT](https://img.shields.io/badge/licença-MIT-blue.svg)](LICENSE)

**[🌐 Site ao vivo](https://arthurlleite.github.io/CoopShield-SOC/)** ·
**[📊 Relatório de exemplo](samples/log-audit/report/report.md)** ·
**[🛡️ Documentação de GRC](docs/grc/README.md)** ·
**[🧭 Decisões (ADRs)](docs/adr/)**

</div>

---

**CoopShield SOC** é uma plataforma de defesa cibernética e **gestão de risco cibernético** para
um ambiente financeiro fictício. Ela lê os logs da rede (firewall, DHCP, VPN/AD, NetFlow e
inventário) e entrega uma **auditoria pronta**:

- **Quem fez:** pessoa e ID.
- **Quando:** data, hora e fuso.
- **De onde:** IP, porta, MAC, VLAN e geolocalização.
- **Qual o risco:** matriz 5×5 e KRIs.
- **O que fazer:** plano de ação 5W2H com dono e prazo.

> [!NOTE]
> Projeto **independente, educacional e de portfólio**. Não possui vínculo com instituições
> financeiras ou empresas reais. Todos os dados, usuários, IPs e incidentes são **sintéticos**
> (IPs externos da RFC 5737, MACs localmente administrados).

## 💡 Por que este projeto existe

Este projeto nasceu da experiência prática. Em trabalhos, projetos e estágios, os mesmos
problemas se repetiam:

<table>
<tr>
<td width="33%" valign="top">

### 🔓 Sistemas falhos em segurança
Serviços expostos, senhas fracas, redes sem segmentação e permissões que ninguém revisava.

**→ Aqui:** 14 detectores transformam essas falhas em achados com evidência, nível de risco e responsável.

</td>
<td width="33%" valign="top">

### ⚙️ Falta de automação
Auditorias feitas à mão, logs copiados para planilhas e relatórios refeitos a cada ciclo.

**→ Aqui:** a auditoria roda sozinha (agendamento, API ou CLI) e entrega o relatório em HTML, Markdown, JSON, CSV e NDJSON.

</td>
<td width="33%" valign="top">

### 📏 Medição insegura ou inexistente
Logs coletados e nunca lidos, indicadores sem limite e risco discutido sem número.

**→ Aqui:** 10 KRIs com limites versionados, matriz 5×5 e trilha de auditoria imutável.

</td>
</tr>
</table>

## 🔎 A auditoria em ação

A CLI audita os logs de exemplo e falha com código `2` quando há risco alto ou crítico, então
pode servir de *gate* num pipeline:

<p align="center"><img src="docs/assets/terminal.svg" alt="Saída real (resumida) da CLI de auditoria" width="90%"></p>

<table>
<tr>
<td width="50%"><a href="https://arthurlleite.github.io/CoopShield-SOC/"><img src="docs/assets/screenshots/home.jpg" alt="Página inicial com globo 3D mostrando conexões de ataque"></a><p align="center"><sub><b>Globo 3D</b>: origens reais dos eventos do cenário (hostis em vermelho)</sub></p></td>
<td width="50%"><a href="https://arthurlleite.github.io/CoopShield-SOC/#/auditoria"><img src="docs/assets/screenshots/auditoria.jpg" alt="Relatório interativo com risco global e matriz de risco"></a><p align="center"><sub><b>Relatório interativo</b>: risco global, matriz P×I, achados e evidências</sub></p></td>
</tr>
<tr>
<td width="50%"><a href="https://arthurlleite.github.io/CoopShield-SOC/#/risco"><img src="docs/assets/screenshots/kris.jpg" alt="Cartões de KRIs com limites âmbar e vermelho"></a><p align="center"><sub><b>KRIs</b>: valor, zonas âmbar/vermelho e controle ISO monitorado</sub></p></td>
<td width="50%"><a href="https://arthurlleite.github.io/CoopShield-SOC/#/ataque"><img src="docs/assets/screenshots/ataque.jpg" alt="Anatomia do ataque pela Cyber Kill Chain"></a><p align="center"><sub><b>Anatomia do ataque</b>: Kill Chain × MITRE ATT&CK, só com logs</sub></p></td>
</tr>
<tr>
<td width="50%"><a href="https://arthurlleite.github.io/CoopShield-SOC/#/arquitetura"><img src="docs/assets/screenshots/arquitetura.jpg" alt="Topologia de rede 3D com VLANs e fluxo do ataque"></a><p align="center"><sub><b>Rede 3D</b>: VLANs, DMZ, VPN e o caminho do ataque animado</sub></p></td>
<td width="50%" align="center"><img src="docs/assets/screenshots/mobile.jpg" alt="Site no celular" width="42%"><p align="center"><sub><b>Responsivo</b>: do celular ao monitor ultrawide</sub></p></td>
</tr>
</table>

## 🧩 O que cada evento responde

Formatos diferentes viram um modelo único no **Elastic Common Schema (ECS)**. É isso que permite
cruzar uma falha de login na VPN com o MAC que recebeu IP no DHCP e com o fluxo que saiu pelo
firewall.

| Pergunta | Campo | Exemplo do cenário |
|---|---|---|
| **Quando?** | `@timestamp` | `2026-12-10T02:31:40-03:00` |
| **Quem?** | `user.name` · `user.id` | `fernanda.lima` · `u-1001` |
| **De onde (rede)?** | `source.ip:port` · `source.mac` · VLAN | `203.0.113.66:58268` · `02:77:aa:00:66:01` |
| **De onde (mundo)?** | `geo` (GeoIP) | Amsterdam / NL |
| **Para onde e como?** | `destination.ip:port` · `network.transport` · flags TCP | `172.16.50.5:443` · TCP |
| **Qual sessão?** | `session.id` | `vpn-d1be7182` |
| **Onde está a prova?** | evidência | `auth.jsonl:25` |

**Fontes suportadas:** syslog netfilter/iptables · ISC dhcpd · ECS JSON Lines (VPN/AD, NetFlow) ·
CSV de inventário (CMDB).

## 🛡️ Detecção: 14 regras explicáveis

A auditoria de logs usa os 14 detectores abaixo. O pipeline em tempo real (Kafka) tem outras
[15 regras YAML](docs/detection-rules/catalog.md) (`RULE-001` a `RULE-015`), cada uma com pontuação
de risco explicável, alerta, incidente e playbook.

<details open>
<summary><b>Ver os detectores</b> (cada um com técnica MITRE ATT&CK, controle ISO 27001 e falsos positivos documentados)</summary>

| ID | Detector | Sinal | ATT&CK | ISO 27001 |
|---|---|---|---|---|
| LA-001 | Força bruta | ≥ 5 falhas na mesma conta em 10 min (+ sucesso) | T1110.001 | A.8.5 |
| LA-002 | Password spraying | Mesmo IP testando ≥ 5 contas em 30 min | T1110.003 | A.5.17 |
| LA-003 | Varredura de portas | ≥ 10 portas distintas em 5 min | T1046 | A.8.8 |
| LA-004 | Serviço admin exposto | RDP/SSH/SMB/WinRM aceito da internet | T1133 | A.8.20 |
| LA-005 | Viagem impossível | Logins que exigiriam > 900 km/h | T1078 | A.8.5 |
| LA-006 | Acesso fora do horário | Sucesso fora de 07h–20h ou no fim de semana | T1078 | A.8.16 |
| LA-007 | Mudança de privilégio | Concessão fora de mudança aprovada | T1098 | A.8.2 |
| LA-008 | Adulteração de logs | Trilha de auditoria limpa/desativada | T1070.001 | A.8.15 |
| LA-009 | Conflito IP × MAC | Mesmo IP com MACs diferentes (ARP spoofing) | T1557.002 | A.8.20 |
| LA-010 | Dispositivo desconhecido | MAC com IP via DHCP fora da CMDB | T1200 | A.5.9 |
| LA-011 | Falha de segregação | VLAN não confiável alcançando a rede interna | T1599 | A.8.22 |
| LA-012 | Movimentação lateral | Um host abrindo SMB/RDP para ≥ 5 hosts | T1021.002 | A.8.22 |
| LA-013 | Exfiltração | ≥ 500 MB de saída para destino externo | T1048 | A.8.12 |
| LA-014 | Qualidade da coleta | Linhas ilegíveis, truncadas ou sem fuso | T1562.006 | A.8.15 |

</details>

## 📈 Gestão de risco cibernético

O módulo aplica o ciclo da ISO/IEC 27005 de forma automatizada:

```mermaid
flowchart LR
    A[📥 Logs<br/>firewall · DHCP · VPN · NetFlow · CMDB] --> B[🧹 Normalização<br/>ECS]
    B --> C[🔍 14 detectores<br/>correlação IP · usuário · MAC · tempo · geo]
    C --> D[⚖️ Matriz 5×5<br/>probabilidade × impacto]
    D --> E[📊 10 KRIs<br/>verde · âmbar · vermelho]
    E --> F[📝 Plano 5W2H<br/>SLA 24h · 7d · 30d · 90d]
    F --> G[📄 Relatório<br/>HTML · MD · JSON · CSV · NDJSON]
    G -. auditoria periódica .-> A
```

| Atividade de risco cibernético | Como o projeto apoia |
|---|---|
| **Auditorias periódicas** | Job agendado (inbox → relatório → arquivo), [programa de auditoria](docs/grc/audit-program.md) com ciclos diário, mensal, trimestral e anual |
| **Monitoramento de riscos cibernéticos** | Detecção contínua sobre os logs e [registro de riscos](docs/grc/risk-register.md) reavaliado a cada ciclo |
| **Identificar e analisar riscos e cenários de incidente** | Matriz P×I, [cenários de incidente](docs/grc/risk-register.md#cenários-de-incidente) e [anatomia do ataque](docs/grc/attack-anatomy.md) pela Kill Chain |
| **Construir e acompanhar indicadores** | [Catálogo de KRIs](docs/grc/kri-catalog.md) com fórmula, fonte e limites; série histórica no MongoDB |
| **Relatórios e apresentações** | Sumário executivo pronto, relatório HTML, planilha CSV e [site interativo](https://arthurlleite.github.io/CoopShield-SOC/) |
| **Planos de ação e mitigação** | 5W2H gerado por achado, com responsável, prazo e custo estimado |
| **Normas** | [ISO 27001/27002/27032](docs/grc/iso-mapping.md), NIST CSF 2.0, MITRE ATT&CK, [CMN 4.893/2021 e LGPD](docs/grc/regulatory-context.md) |
| **Arquitetura de rede** | [Rede de referência](docs/grc/network-architecture.md): TCP/IP, LAN, WAN, VLAN, DMZ, VPN e links redundantes |

## 🏗️ Arquitetura

**Monólito modular orientado a eventos**, em Java 21 / Spring Boot 3.5 com arquitetura hexagonal
e DDD. O frontend é React 19 + Three.js e roda em modo demonstração (estático, no GitHub Pages)
ou conectado à API. O painel do SOC, o centro de alertas, a investigação de incidentes, o
laboratório e a proteção de dados funcionam nos dois modos: na demonstração, um motor no
navegador reproduz as regras, o risco e as máquinas de estado do backend sobre dados sintéticos
([detalhes](frontend/README.md#modos-e-conexão-com-o-backend)).

```mermaid
flowchart TB
    subgraph Fontes
        FW[Firewall]
        DHCP[DHCP]
        VPN[VPN / AD]
        NF[NetFlow]
        CMDB[(CMDB)]
    end
    subgraph Backend["Backend · Spring Boot (hexagonal)"]
        ING[eventingestion] -->|Kafka| NORM[eventnormalization]
        NORM -->|Kafka| DET[detection]
        DET -->|Kafka| RISK[risk]
        LA[logaudit<br/>parsers · detectores · KRIs · relatórios]
        AUD[audit<br/>trilha imutável]
        IAM[identity · accesscontrol<br/>JWT · RBAC]
    end
    DB[(MongoDB)]
    UI[Frontend React + Three.js<br/>GitHub Pages]
    Fontes --> ING
    Fontes --> LA
    LA --> DB
    RISK --> DB
    LA --> AUD
    DB --> UI
```

Detalhes em [docs/architecture/overview.md](docs/architecture/overview.md) e nos
[16 ADRs](docs/adr/).

## 🧰 Tecnologias

| Camada | Stack |
|---|---|
| **Backend** | Java 21 · Spring Boot 3.5 · Spring Security + JWT · Spring Data MongoDB · Spring for Apache Kafka · OpenAPI |
| **Dados e eventos** | Apache Kafka · MongoDB · Elastic Common Schema · NDJSON para SIEM |
| **Segurança** | MITRE ATT&CK · RBAC · tokenização · CSP · neutralização de *CSV injection* · STRIDE |
| **Frontend** | React 19 · TypeScript 6 · Vite 8 · Three.js · React Three Fiber · postprocessing (bloom) |
| **Qualidade** | JUnit 5 · AssertJ · Mockito · Testcontainers · JaCoCo · Vitest · Testing Library · Playwright · k6 · oxlint |
| **DevSecOps** | GitHub Actions (CI + deploy no Pages) · CodeQL · gitleaks · Trivy · SBOM CycloneDX · dependency review · Dependabot · Docker · Docker Compose |

## 🚀 Como executar

<details open>
<summary><b>Auditoria de logs pela CLI</b> (só precisa de Java 21 e Maven)</summary>

```bash
cd backend
mvn -q -pl logaudit -am install -DskipTests
CP="logaudit/target/classes:$(mvn -q -pl logaudit dependency:build-classpath -Dmdep.outputFile=/dev/stdout)"

# Cenário sintético completo
java -cp "$CP" com.coopshield.soc.logaudit.infrastructure.cli.LogAuditCli --sample --output ./auditoria

# Seus próprios logs (netfilter, dhcpd, ECS JSON Lines, CSV de inventário)
java -cp "$CP" com.coopshield.soc.logaudit.infrastructure.cli.LogAuditCli --input /var/log/coleta --output ./auditoria
```

</details>

<details>
<summary><b>API REST e agendamento</b></summary>

```bash
cd backend
mvn spring-boot:run -pl app -am -Dspring-boot.run.profiles=local
# Swagger UI: http://localhost:8080/swagger-ui.html
# POST /api/v1/audit/log-audits          (upload multipart dos logs)
# POST /api/v1/audit/log-audits/sample   (cenário sintético)
# GET  /api/v1/audit/log-audits/{id}/report.html | report.md | records.csv | records.ndjson
```

No perfil `local`, tudo o que for copiado para `./data/log-audit/inbox` é auditado a cada 15
minutos. O acesso é restrito aos perfis `AUDITOR` e `SOC_MANAGER`.

</details>

<details>
<summary><b>Frontend e stack completa</b></summary>

```bash
# Site (http://localhost:5173), Node 22+
cd frontend && npm install && npm run dev

# Stack completa (backend + frontend + MongoDB + Kafka)
cd infrastructure && cp .env.example .env && docker compose up --build
```

Com a stack no ar, abra `http://localhost:8081/#/entrar` (ou o site público, apontando para
`http://localhost:8080`) e entre com um usuário sintético para usar o SOC em modo ao vivo.

</details>

## 🗺️ Status

| Fase | Status |
|------|:------:|
| 0. Arquitetura e documentação inicial | ✅ |
| 1. Estrutura do back-end e front-end | ✅ |
| 2. Autenticação e autorização | ✅ |
| 3. MongoDB e modelos de domínio | ✅ |
| 4. Kafka e ingestão de eventos | ✅ |
| 5. Simulador e dados sintéticos | ✅ |
| 6. Motor de detecção | ✅ |
| 7. Motor de risco | ✅ |
| 8. Alertas, incidentes e playbooks | ✅ |
| 9. Proteção de dados (tokenização, cofre, destokenização auditada) | ✅ |
| ➕ Auditoria automatizada de logs e documentação de GRC | ✅ |
| 10. Dashboard e laboratório visual | ✅ |
| 11. Observabilidade (Prometheus, Grafana, OpenTelemetry) | ✅ |
| 12. Testes e DevSecOps | ✅ |
| 13. GitHub Pages e modo demonstração | ✅ |
| 14. Documentação, validação e entrega final | ✅ |

Veja o [roadmap completo](docs/roadmap.md).

## 📚 Documentação

| Produto e arquitetura | Risco e conformidade | Engenharia |
|---|---|---|
| [Visão do produto](docs/product/vision.md) | [GRC: visão geral](docs/grc/README.md) | [Decisões (ADRs)](docs/adr/) |
| [Personas e casos de uso](docs/product/personas-use-cases.md) | [Registro de riscos](docs/grc/risk-register.md) | [Backend](backend/README.md) |
| [Arquitetura](docs/architecture/overview.md) | [Catálogo de KRIs](docs/grc/kri-catalog.md) | [Frontend](frontend/README.md) |
| [Perfis e permissões](docs/architecture/roles-permissions.md) | [Mapeamento ISO](docs/grc/iso-mapping.md) | [Catálogo de eventos](docs/event-catalog/events.md) |
| [Modelo de ameaça (STRIDE)](docs/threat-model/stride.md) | [Programa de auditoria](docs/grc/audit-program.md) | [Regras de detecção](docs/detection-rules/catalog.md) |
| [Riscos técnicos](docs/architecture/technical-risks.md) | [Anatomia do ataque](docs/grc/attack-anatomy.md) | [Política de segurança](SECURITY.md) |
| [Estrutura do repositório](docs/architecture/repository-structure.md) | [Contexto regulatório](docs/grc/regulatory-context.md) | [Contribuição](CONTRIBUTING.md) |
| | | [Testes e DevSecOps](docs/devsecops.md) |

## ⚖️ Independência e dados sintéticos

Este projeto não possui vínculo com bancos, cooperativas, empresas de segurança ou instituições
financeiras reais. Não usa logotipos, identidade visual proprietária, nomes de clientes ou
funcionários reais, dados bancários reais nem qualquer informação confidencial.

---

<div align="center">

Desenvolvido por **Arthur Carvalho Leite** · distribuído sob a licença [MIT](LICENSE)

<sub>Se este projeto foi útil, deixe uma ⭐ no repositório.</sub>

</div>
