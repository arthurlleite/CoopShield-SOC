# Catálogo de Indicadores-Chave de Risco (KRIs)

Os KRIs são calculados automaticamente a cada auditoria de logs pelo `KriCalculator`
(`backend/logaudit`). Cada indicador tem fórmula, fonte, limites e o controle da
ISO/IEC 27001:2022 (Anexo A) que ele monitora.

**Status:** Verde (dentro do apetite) · Âmbar (atenção) · Vermelho (fora do
apetite, exige plano de ação).

| ID | Indicador | Fórmula | Fonte | Âmbar | Vermelho | Sentido | Controle |
|---|---|---|---|:-:|:-:|:-:|---|
| KRI-01 | Taxa de falhas de autenticação | falhas de login ÷ tentativas de login × 100 | VPN / AD (ECS) | ≥ 5 % | ≥ 15 % | ↓ melhor | A.8.5 |
| KRI-02 | Contas sob ataque de credenciais | nº de contas alvo de força bruta ou spraying | VPN / AD | ≥ 1 | ≥ 5 | ↓ | A.5.17 |
| KRI-03 | Contas com indício de comprometimento | força bruta seguida de sucesso, ou viagem impossível | VPN / AD + GeoIP | ≥ 1 | ≥ 1 | ↓ | A.5.17 |
| KRI-04 | Serviços administrativos expostos à internet | conexões aceitas de IP externo em 22, 23, 135, 445, 3389, 5985, 5986 | Firewall | ≥ 1 | ≥ 1 | ↓ | A.8.20 |
| KRI-05 | Cobertura do inventário de ativos | MACs observados presentes na CMDB ÷ MACs observados × 100 | DHCP + CMDB | ≤ 98 % | ≤ 90 % | ↑ melhor | A.5.9 |
| KRI-06 | Logins fora do horário comercial | logins bem-sucedidos fora de 07h–20h ou em fim de semana | VPN / AD | ≥ 3 | ≥ 10 | ↓ | A.8.16 |
| KRI-07 | Volume suspeito enviado para fora | soma (GB) dos fluxos classificados como possível exfiltração | NetFlow (ECS) | ≥ 0,5 GB | ≥ 1 GB | ↓ | A.8.12 |
| KRI-08 | Tráfego bloqueado no firewall | conexões negadas ÷ conexões registradas × 100 | Firewall | ≥ 20 % | ≥ 40 % | ↓ | A.8.20 |
| KRI-09 | Integridade da coleta de logs | linhas interpretadas ÷ linhas recebidas × 100 | Todas | ≤ 99,5 % | ≤ 97 % | ↑ | A.8.15 |
| KRI-10 | Achados de risco alto ou crítico | achados com score ≥ 12 na matriz 5×5 | Relatório | ≥ 1 | ≥ 3 | ↓ | A.5.7 / A.5.24 |

## Valores no cenário de exemplo

Calculados sobre os logs sintéticos de [`samples/log-audit/logs`](../../samples/log-audit/logs/)
(dia 10/12/2026, 410 eventos):

| ID | Valor | Status | Leitura |
|---|---|:-:|---|
| KRI-01 | 47,17 % | Vermelho | Quase metade dos logins falhou: ataque de credenciais em andamento |
| KRI-02 | 11 contas | Vermelho | Spraying atingiu várias contas a partir do mesmo IP externo |
| KRI-03 | 2 contas | Vermelho | Uma conta com força bruta seguida de sucesso e outra com viagem impossível |
| KRI-04 | 1 serviço | Vermelho | RDP do jump server aceitando conexões da internet |
| KRI-05 | 88 % | Vermelho | Dispositivos ativos na rede que não constam na CMDB |
| KRI-06 | 3 logins | Âmbar | Acessos noturnos que precisam de justificativa |
| KRI-07 | 2,29 GB | Vermelho | Grande volume do servidor de arquivos financeiro para IP externo |
| KRI-08 | 27,16 % | Âmbar | Volume de bloqueios elevado por causa da varredura |
| KRI-09 | 99,55 % | Verde | Duas linhas truncadas; coleta ainda dentro do limite |
| KRI-10 | 14 achados | Vermelho | Exige tratamento como incidente |

## Boas práticas aplicadas

- **Indicador antecedente × consequente:** KRI-01, 04, 05 e 08 antecipam o problema;
  KRI-03, 07 e 10 mostram que ele já aconteceu.
- **Limites explícitos e versionados:** os limites estão no código e nesta tabela;
  mudar um limite é uma mudança revisável, não uma planilha editada em silêncio.
- **Rastreabilidade:** cada valor no relatório traz a descrição do numerador e do
  denominador (por exemplo, "25 falhas em 53 tentativas de login").
- **Série histórica:** cada relatório fica persistido no MongoDB
  (`log_audit_reports`), o que permite acompanhar a tendência dos KRIs entre ciclos.
