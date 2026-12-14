# Amostra: auditoria automatizada de logs

Logs **100 % sintéticos** de um dia (10/12/2026) numa cooperativa fictícia e o relatório
de auditoria que o módulo `logaudit` gera a partir deles. Os endereços seguem a RFC 5737
(documentação) e a RFC 1918; os MACs são localmente administrados (`02:`).

## Entradas — [`logs/`](logs/)

| Arquivo | Formato | Conteúdo |
|---|---|---|
| `firewall.log` | syslog netfilter/iptables (RFC 3339) | Conexões aceitas/negadas com MAC, VLAN, IP, porta, protocolo e flags TCP |
| `dhcp.log` | ISC dhcpd | DISCOVER/OFFER/REQUEST/ACK: qual MAC recebeu qual IP, em qual VLAN |
| `auth.jsonl` | Elastic Common Schema (JSON Lines) | Logins VPN/AD com usuário, ID, resultado, IP, MAC, sessão; eventos de privilégio e limpeza de log |
| `netflow.jsonl` | ECS (JSON Lines) | Fluxos de rede com bytes, pacotes, origem e destino |
| `asset-inventory.csv` | CSV de CMDB | 32 ativos: hostname, MAC, IP, VLAN, área, criticidade |

## Saídas — [`report/`](report/)

| Arquivo | Para quem |
|---|---|
| [`report.html`](report/report.html) | Gestão e auditoria: relatório visual completo (abra no navegador) |
| [`report.md`](report/report.md) | Leitura direta no GitHub |
| `report.json` | Integração (é o mesmo payload da API e alimenta o site do projeto) |
| `records.csv` | Planilha de evidências (Excel), um evento normalizado por linha |
| `records.ndjson` | Eventos em ECS para ingestão em SIEM (Elastic, OpenSearch, Splunk, Sentinel) |

## Resultado

**Risco global crítico (100/100)**, com 15 achados (6 críticos, 8 altos, 1 baixo), 7 de
10 KRIs em vermelho e 6 fases da Cyber Kill Chain cobertas. A história completa está em
[Anatomia de um ataque](../../docs/grc/attack-anatomy.md).

## Regenerar

```bash
cd backend && mvn -q -pl logaudit -am install -DskipTests
CP="logaudit/target/classes:$(mvn -q -pl logaudit dependency:build-classpath -Dmdep.outputFile=/dev/stdout)"
java -cp "$CP" com.coopshield.soc.logaudit.infrastructure.cli.LogAuditCli \
  --sample --write-sample-logs ../samples/log-audit/logs \
  --output ../samples/log-audit/report --generated-at 2026-12-11T09:00:00Z
```

O gerador é determinístico (semente fixa): com o mesmo `--generated-at`, os arquivos
saem idênticos.
