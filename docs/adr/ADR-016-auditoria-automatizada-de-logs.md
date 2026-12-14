# ADR-016: Auditoria Automatizada de Logs

- **Status:** Aceito
- **Data:** 2026-12-14

## Contexto

O pipeline das Fases 4 a 7 analisa eventos **que o próprio sistema gera** (simulação →
ingestão → detecção → risco). Na prática de risco cibernético, a maior parte do trabalho
recai sobre logs **que já existem** em firewalls, servidores de autenticação, VPN, DHCP e
coletores de fluxo. Esses logs são auditados periodicamente, à mão, em planilhas, e o
resultado vira um relatório para o comitê de riscos e um plano de ação a acompanhar.

Os problemas recorrentes desse processo manual são:

- **falta de automação:** cada auditoria recomeça do zero, sem repetibilidade;
- **falta de medição:** sem indicadores com limite definido, não há como dizer se o risco
  subiu ou desceu de um mês para o outro;
- **evidência fraca:** conclusões sem rastro até a linha de log de origem;
- **visão parcial:** cada fonte analisada isoladamente, quando um ataque real atravessa
  firewall, VPN, AD, DHCP e rede (camadas 2 a 7) em sequência.

## Decisão

Criar o módulo `logaudit`, independente do pipeline Kafka, que recebe arquivos de log
heterogêneos e produz um **relatório de auditoria completo e reproduzível**.

### Entrada: leitura multi-formato, linha a linha

| Formato | Exemplo de fonte | Campos extraídos |
|---|---|---|
| netfilter/iptables via syslog (RFC 3339) | firewall de borda e de núcleo | data/hora com fuso, equipamento, ação (ACCEPT/DROP), IP e porta de origem/destino, protocolo, flags TCP, **MAC de origem** (bytes 7–12 do cabeçalho Ethernet no campo `MAC=`), **VLAN** (subinterface 802.1Q `eth1.20`) |
| ISC dhcpd via syslog | servidor DHCP | IP ↔ MAC ↔ hostname ↔ VLAN |
| JSON Lines com nomes **ECS** (Elastic Common Schema), chaves achatadas ou aninhadas | VPN, AD/IdP, Winlogbeat/Filebeat, NetFlow/IPFIX | usuário, ID, sessão, IP/porta, MAC, geolocalização, bytes enviados, usuário-alvo |
| CSV de inventário (CMDB) | exportação de ativos | hostname, MAC, IP, VLAN, área dona, criticidade 1–5 |

O formato é detectado **por linha**, não por arquivo (um syslog central mistura fontes).
Linha ilegível não aborta a auditoria: vira `ParseError` (sem guardar o conteúdo da linha)
e alimenta o KRI de integridade da coleta. Timestamps sem fuso horário são rejeitados de
propósito, porque sem fuso não há correlação entre fontes (ISO/IEC 27002 8.17).

### Análise: 14 detectores puros e explicáveis

Cada detector é uma função pura (sem banco, rede ou relógio) que devolve achados com
evidência `arquivo:linha`, mapeamento para **MITRE ATT&CK**, fase da **Cyber Kill Chain**,
controles **ISO/IEC 27001:2022 (Anexo A)** e subcategorias **NIST CSF 2.0**, recomendação e
notas de falso positivo.

| ID | Detector | Técnica MITRE | Limite padrão |
|---|---|---|---|
| LA-001 | Força bruta (e sucesso subsequente → conta comprometida) | T1110.001 / T1078 | 5 falhas da mesma conta em 10 min |
| LA-002 | Password spraying | T1110.003 | 1 origem falhando em 5 contas em 30 min |
| LA-003 | Varredura de portas (externa = reconhecimento, interna = descoberta) | T1595.001 / T1046 | 10 portas distintas em 5 min |
| LA-004 | Serviço administrativo exposto à internet | T1133 | qualquer ACCEPT externo para 22/23/135/445/3389/5985/5986 |
| LA-005 | Viagem impossível (haversine) | T1078 | > 900 km/h e > 500 km |
| LA-006 | Acesso fora do horário/fim de semana | T1078 | fora de 07h–20h (America/Sao_Paulo) |
| LA-007 | Concessão de privilégio / criação de conta | T1098 | qualquer; crítico se conta de serviço ou fora do horário |
| LA-008 | Limpeza/desativação de log de auditoria | T1070.001 | qualquer |
| LA-009 | Conflito IP × MAC (ARP spoofing) | T1557.002 | 2+ MACs para o mesmo IP interno (exclui VPN) |
| LA-010 | Dispositivo fora do inventário | T1200 | MAC não cadastrado (só com inventário) |
| LA-011 | Falha de segregação de VLAN | T1599 | ACCEPT de VLAN não confiável (99) para rede interna |
| LA-012 | Movimentação lateral | T1021.002 | 5 hosts internos em portas administrativas em 30 min |
| LA-013 | Possível exfiltração | T1048 | 500 MB de um host interno para um destino externo |
| LA-014 | Qualidade/integridade da coleta | T1562.006 | qualquer linha ilegível |

Os limites ficam em `AnalysisSettings` (nenhum número "mágico" dentro dos detectores) e
cada detector tem teste positivo e teste negativo logo abaixo do limite
(`DetectorsTest`).

**Endereços MAC em tráfego roteado:** o firewall só enxerga o MAC do último salto. Por
isso, registros de origem externa ou de clientes VPN não entram na análise de camada 2
(LA-009/LA-010). Sem essa regra, o roteador do provedor apareceria como "dispositivo
desconhecido".

### Classificação: matriz 5×5, uma única regra

Probabilidade (1–5) × impacto (1–5), no estilo da ISO/IEC 27005. O impacto usa a
**criticidade do ativo no inventário** quando o ativo é conhecido. A severidade nunca é
atribuída diretamente: ela sempre deriva da pontuação (≥ 20 crítico, ≥ 12 alto, ≥ 6
médio, senão baixo).

Risco global (0–100) = `min(100, 4 × maior pontuação + 0,5 × soma das demais)`: o pior
risco domina, mas o acúmulo de riscos menores também eleva o nível.

### Saída: o relatório que o comitê de riscos precisa

- **Sumário executivo** gerado a partir dos números (incluindo alerta de intrusão
  encadeada quando os achados cobrem 3+ fases da Kill Chain).
- **10 KRIs** com fórmula, unidade, limites âmbar/vermelho explícitos e controle ISO.
- **Matriz de risco** 5×5 com a contagem de achados.
- **Plano de ação 5W2H**, um item por achado. O prazo vem do nível de risco (crítico 1 dia,
  alto 7, médio 30, baixo 90) e o responsável vem do tipo de controle.
- **Linha do tempo** (anatomia do ataque) e **atividade por usuário**: quem, quando, de onde
  (IP, MAC, localidade), falhas, acessos fora do horário.
- **Visão de rede** (camadas 2–4): permitidas/bloqueadas, protocolos, portas, VLANs.
- **Cobertura de controles ISO/IEC 27001:2022.**
- Exportações: HTML autocontido (imprimível em PDF, servido com CSP `default-src 'none'`),
  Markdown, JSON, **CSV de evidências** (com neutralização de *CSV injection*) e **NDJSON
  ECS** para ingestão em Elastic/OpenSearch/Wazuh/Splunk.

### Automação: três gatilhos, mesmo motor

1. **API** (`/api/v1/audit/log-audits`): upload multipart, conjunto de demonstração,
   listagem, consulta e downloads. Perfis `AUDITOR` e `SOC_MANAGER`.
2. **Job agendado** (`coopshield.logaudit.schedule.*`): no horário do cron, audita tudo o
   que chegou na pasta de entrada, grava o pacote na pasta de saída e arquiva os arquivos
   auditados. Desligado por padrão.
3. **CLI sem Spring** (`LogAuditCli`): para servidor de logs, cron ou pipeline de CI. Sai
   com código 2 quando há achado alto ou crítico.

Toda geração de relatório é registrada na trilha de auditoria do próprio sistema
(`LOG_AUDIT_REPORT_GENERATED`, via `AuditPort`). A auditoria também é auditada.

### Persistência

`log_audit_reports` guarda os campos de listagem e o relatório completo em JSON
(`payload`), preservando exatamente o que foi entregue ao auditor na data (evidência
imutável). `logaudit` não lê coleções de outros módulos.

## Alternativas Consideradas

- **Reaproveitar o pipeline Kafka/`detection`:** rejeitada. Aquele pipeline processa
  eventos em tempo real, um a um, com regras por evento. A auditoria é retrospectiva,
  em lote, correlaciona fontes diferentes (DHCP × firewall × inventário) e precisa de
  um relatório versionado. Misturar os dois acoplaria ritmos e responsabilidades
  diferentes.
- **Usar diretamente um SIEM (Elastic/Wazuh):** fora do escopo de um projeto educacional
  autocontido. A exportação NDJSON ECS mantém o caminho aberto para isso.
- **Guardar IP em hash, como no pipeline principal (ADR-013):** rejeitada para este
  módulo. A finalidade da auditoria é justamente rastrear IP, MAC e usuário até a
  evidência, e o acesso é restrito a `AUDITOR`/`SOC_MANAGER`. Os dados de demonstração
  usam apenas faixas privadas (RFC 1918), faixas de documentação (RFC 5737) e MACs
  localmente administrados (prefixo `02:`), que não pertencem a ninguém.
- **GeoIP real:** substituído por `SyntheticGeoIpResolver` (faixas RFC 5737). A porta
  `GeoIpResolver` permite trocar por uma base real sem tocar nos detectores.

## Consequências

- O projeto passa a demonstrar o ciclo completo de uma **auditoria periódica de riscos
  cibernéticos**: coleta → análise → classificação → indicadores → plano de ação →
  acompanhamento.
- Limites e pesos são decisões documentadas aqui e em `AnalysisSettings`. Qualquer
  recalibração deve atualizar os dois.
- O conjunto sintético (`SampleLogGenerator`) é determinístico e serve tanto de
  demonstração (site e API) quanto de teste de regressão: os 14 detectores precisam
  reconhecer a sua parte da intrusão.

## Referências

- [ADR-013: Pipeline de Ingestão e Normalização](ADR-013-pipeline-ingestao-normalizacao.md)
- [ADR-015: Motor de Risco](ADR-015-motor-de-risco.md)
- [Programa de Gestão de Riscos Cibernéticos](../grc/README.md)
- MITRE ATT&CK Enterprise; Lockheed Martin Cyber Kill Chain; ISO/IEC 27001:2022 Anexo A;
  ISO/IEC 27002:2022; ISO/IEC 27005:2022; NIST CSF 2.0; Elastic Common Schema 8.x.
