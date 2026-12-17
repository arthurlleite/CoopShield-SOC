# Programa de Auditoria Periódica de Risco Cibernético

Este programa define **o que** é auditado, **com que frequência**, **com quais
evidências** e **quem** participa. A parte repetitiva (coletar, normalizar, correlacionar
e medir) é automatizada pelo módulo `logaudit`; as pessoas ficam com a análise, a
priorização e o acompanhamento.

## Objetivos

1. Verificar, de forma contínua, se os controles de segurança da informação estão
   operando como esperado (ISO/IEC 27001:2022, cláusula 9.2).
2. Identificar riscos e cenários de incidente a partir de evidência real (logs), e não
   apenas de questionários.
3. Medir a exposição com KRIs e acompanhar a tendência entre ciclos.
4. Garantir que cada desvio tenha plano de ação com responsável, prazo e verificação
   de eficácia.

## Ciclos

| Ciclo | Frequência | Escopo | Como é executado | Saída |
|---|---|---|---|---|
| **Contínuo** | A cada 15 min (perfil `local`) | Logs que chegam na *inbox* | `ScheduledLogAuditJob`: lê, analisa, salva e arquiva | Relatório persistido + evento `LOG_AUDIT_REPORT_GENERATED` |
| **Diário** | 1×/dia | Logs D-1 de firewall, VPN/AD, DHCP, NetFlow + CMDB | CLI ou API (`POST /api/v1/audit/log-audits`) | Relatório HTML/MD/JSON + CSV de eventos; triagem pelo SOC |
| **Mensal** | 1×/mês | Tendência dos KRIs; status do plano de ação; revisão de contas privilegiadas | Consolidação dos relatórios do mês | Painel de KRIs e pendências para o gestor de risco |
| **Trimestral** | 1×/trimestre | Registro de riscos; regras de firewall; teste de segmentação; teste de restauração | Auditoria interna amostral + resultados automatizados | Registro de riscos revisado; parecer de auditoria |
| **Anual** | 1×/ano | Política de segurança cibernética, plano de ação e resposta a incidentes | Revisão formal | Relatório anual para a alta administração (ver [contexto regulatório](regulatory-context.md)) |

## Roteiro de testes de auditoria (amostra)

| # | Controle | Teste | Evidência | Automatizado |
|---|---|---|---|:-:|
| T-01 | 8.5 Autenticação segura | Taxa de falhas e contas sob ataque dentro do apetite? | KRI-01, KRI-02, achados LA-001/002 | Sim |
| T-02 | 8.20 Segurança de redes | Algum serviço administrativo aceita conexão da internet? | KRI-04, achado LA-004 | Sim |
| T-03 | 5.9 Inventário | Todo MAC que recebeu IP via DHCP consta na CMDB? | KRI-05, achado LA-010 | Sim |
| T-04 | 8.22 Segregação | VLANs não confiáveis alcançam a rede interna? | Achado LA-011 | Sim |
| T-05 | 8.2 / 5.18 Privilégios | Toda concessão de privilégio tem mudança aprovada? | Achado LA-007 × sistema de change | Parcial |
| T-06 | 8.15 Registro de logs | Houve limpeza de logs ou perda de coleta? | Achados LA-008/014, KRI-09 | Sim |
| T-07 | 8.12 Vazamento | Algum fluxo de saída fora do baseline de volume? | KRI-07, achado LA-013 | Sim |
| T-08 | 5.24 Incidentes | Achados críticos viraram incidente em até 24 h? | Plano de ação × registro de incidentes | Parcial |
| T-09 | 8.13 Backup | Restauração testada no trimestre? | Relatório do teste | Não |
| T-10 | 6.3 Conscientização | Campanha realizada e índice de clique medido? | Relatório da campanha | Não |

## Papéis (RACI)

| Atividade | Analista de risco cibernético | SOC | Gestor de risco | TI / Infra | Auditoria interna |
|---|:-:|:-:|:-:|:-:|:-:|
| Executar a auditoria automatizada | R | A | I | C | I |
| Triar achados e abrir incidente | C | R/A | I | C | I |
| Atualizar registro de riscos e KRIs | R | C | A | C | I |
| Executar plano de ação | I | C | A | R | I |
| Verificar eficácia das ações | R | C | A | C | C |
| Auditoria independente do processo | I | I | I | I | R/A |

> R = responsável · A = aprovador · C = consultado · I = informado. No CoopShield SOC
> os perfis `AUDITOR` e `SOC_MANAGER` são os únicos com acesso às auditorias de log
> ([perfis e permissões](../architecture/roles-permissions.md)).

## Garantias de qualidade da evidência

- **Rastreabilidade:** cada evidência aponta o arquivo e a linha de origem.
- **Integridade da coleta:** linhas ilegíveis não são descartadas em silêncio. Elas
  viram o achado LA-014 e entram no KRI-09.
- **Reprodutibilidade:** dado o mesmo conjunto de logs, o relatório é idêntico
  (análise determinística, sem amostragem aleatória).
- **Segregação de funções:** quem gera a auditoria fica registrado na trilha de
  auditoria da plataforma, que não pode ser editada pela API.
- **Segurança do próprio relatório:** HTML com CSP restritiva, CSV com neutralização de
  fórmulas (proteção contra *CSV injection*) e nomes de arquivo sanitizados.

## Como executar

```bash
cd backend && mvn -q -pl logaudit -am install -DskipTests
CP="logaudit/target/classes:$(mvn -q -pl logaudit dependency:build-classpath -Dmdep.outputFile=/dev/stdout)"

# Auditoria do cenário de exemplo (gera os logs sintéticos e audita)
java -cp "$CP" com.coopshield.soc.logaudit.infrastructure.cli.LogAuditCli --sample --output ./relatorio

# Auditoria de logs reais (netfilter/iptables, ISC dhcpd, ECS JSON Lines e CSV de inventário)
java -cp "$CP" com.coopshield.soc.logaudit.infrastructure.cli.LogAuditCli --input /var/log/coleta --output ./relatorio
```

Detalhes completos no [README do backend](../../backend/README.md) e no
[ADR-016](../adr/ADR-016-auditoria-automatizada-de-logs.md). O código de saída `2`
indica achado de risco alto ou crítico, o que permite usar a CLI como *gate* num
pipeline.
