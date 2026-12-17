# Auditoria de logs - conjunto sintético 2026-12-10

> Relatório gerado automaticamente pelo CoopShield SOC. Dados sintéticos - ambiente educacional.

| Campo | Valor |
|---|---|
| ID do relatório | `168dac20-5881-4157-bb6b-4831d919fd53` |
| Gerado em | 11/12/2026 06:00:00 (America/Sao_Paulo) |
| Gerado por | coopshield-cli (gatilho: CLI) |
| Período | 10/12/2026 00:06:00 a 10/12/2026 23:18:00 |
| Volume | 444 linhas, 410 eventos, 2 ilegíveis, 32 ativos no inventário |
| **Risco global** | **CRÍTICO (100/100)** |

## 1. Sumário executivo

Foram auditadas 5 fontes de log (444 linhas, 410 eventos normalizados) do período 10/12/2026 00:06 a 10/12/2026 23:18 (America/Sao_Paulo), confrontadas com um inventário de 32 ativos.

Nível de risco global: CRÍTICO (100/100). Foram identificados 15 achados: 6 críticos, 8 altos, 0 médios e 1 baixos.

Principais riscos: F-01 - Possível exfiltração de dados: 2.29 GB para 203.0.113.66 (Crítico); F-02 - Falha de segregação: VLAN não confiável alcança a rede interna (Crítico); F-03 - Conta provavelmente comprometida por força bruta: fernanda.lima (Crítico).

Os achados cobrem 6 fases da Cyber Kill Chain (Ações no objetivo (Actions on Objectives), Entrega (Delivery), Exploração (Exploitation), Instalação (Installation), Reconhecimento (Reconnaissance), Transversal (monitoramento)), o que sugere uma intrusão encadeada e não eventos isolados: recomenda-se tratar o conjunto como incidente de segurança.

7 de 10 indicadores-chave de risco (KRIs) estão em vermelho. O plano de ação anexo traz 15 itens 5W2H com prazos derivados do nível de risco (crítico 24h, alto 7 dias, médio 30 dias, baixo 90 dias).

Distribuição por categoria: Vazamento de dados (1), Segurança de rede e perímetro (3), Credenciais e acesso (5), Movimentação lateral (1), Gestão de identidades e privilégios (1), Integridade de logs (2), Gestão de ativos (1), Reconhecimento e descoberta (1).

## 2. Escopo e fontes

| Fonte | Formato detectado | Linhas | Eventos | Erros |
|---|---|---:|---:|---:|
| firewall.log | netfilter/iptables (syslog) | 164 | 162 | 2 |
| dhcp.log | ISC dhcpd (syslog) | 46 | 46 | 0 |
| auth.jsonl | ECS JSON Lines | 79 | 79 | 0 |
| netflow.jsonl | ECS JSON Lines | 123 | 123 | 0 |
| asset-inventory.csv | Inventário de ativos (CSV) | 32 | 32 | 0 |

## 3. Indicadores-chave de risco (KRIs)

| KRI | Indicador | Valor | Limites (ambar/vermelho) | Status | Controle |
|---|---|---:|---|---|---|
| KRI-01 | Taxa de falhas de autenticação<br><sub>25 falhas em 53 tentativas de login</sub> | 47.17 % | >= 5 / 15 | Vermelho | A.8.5 Autenticação segura |
| KRI-02 | Contas sob ataque de credenciais<br><sub>Contas alvo de força bruta ou password spraying</sub> | 11 contas | >= 1 / 5 | Vermelho | A.5.17 Informações de autenticação |
| KRI-03 | Contas com indício de comprometimento<br><sub>Força bruta seguida de sucesso ou viagem impossível</sub> | 2 contas | >= 1 / 1 | Vermelho | A.5.17 Informações de autenticação |
| KRI-04 | Serviços administrativos expostos a internet<br><sub>RDP/SSH/SMB/WinRM aceitos a partir de IP externo</sub> | 1 serviços | >= 1 / 1 | Vermelho | A.8.20 Segurança de redes |
| KRI-05 | Cobertura do inventário de ativos<br><sub>3 de 25 MACs observados fora do inventário</sub> | 88 % | <= 98 / 90 | Vermelho | A.5.9 Inventário de ativos |
| KRI-06 | Logins fora do horário comercial<br><sub>Logins bem-sucedidos fora do expediente ou em fim de semana</sub> | 3 logins | >= 3 / 10 | Ambar | A.8.16 Atividades de monitoramento |
| KRI-07 | Volume suspeito enviado para fora<br><sub>Soma dos fluxos classificados como possível exfiltração</sub> | 2.29 GB | >= 0.50 / 1 | Vermelho | A.8.12 Prevenção de vazamento de dados |
| KRI-08 | Tráfego bloqueado no firewall<br><sub>44 de 162 conexões registradas</sub> | 27.16 % | >= 20 / 40 | Ambar | A.8.20 Segurança de redes |
| KRI-09 | Integridade da coleta de logs<br><sub>442 de 444 linhas interpretadas</sub> | 99.55 % | <= 99.50 / 97 | Verde | A.8.15 Registro de logs |
| KRI-10 | Achados de risco alto ou crítico<br><sub>Achados que exigem tratamento em até 7 dias</sub> | 14 achados | >= 1 / 3 | Vermelho | A.5.7 Inteligência de ameaças / A.5.24 Gestão de incidentes |

## 4. Matriz de risco (probabilidade x impacto)

| Prob. \ Impacto | 1 | 2 | 3 | 4 | 5 |
|---|---|---|---|---|---|
| **5** | . | . | . | **2** | **1** |
| **4** | . | . | **4** | **4** | **3** |
| **3** | . | . | . | . | . |
| **2** | . | **1** | . | . | . |
| **1** | . | . | . | . | . |

## 5. Achados

### F-01 - Possível exfiltração de dados: 2.29 GB para 203.0.113.66

| | |
|---|---|
| Nível | **Crítico** (P5 x I5 = 25/25) |
| Categoria | Vazamento de dados |
| MITRE ATT&CK | T1048 Exfiltration Over Alternative Protocol - Exfiltration |
| Cyber Kill Chain | Ações no objetivo (Actions on Objectives) |
| ISO/IEC 27001:2022 | A.8.12 Prevenção de vazamento de dados; A.5.14 Transferência de informações; A.5.24 Planejamento da gestão de incidentes |
| NIST CSF 2.0 | DE.CM-01, PR.DS-02, RS.CO-02 |
| Usuários | - |
| IPs | 10.10.10.20, 203.0.113.66 |
| Ativos / MACs | - |
| Janela | 10/12/2026 03:13:00 a 10/12/2026 03:35:00 |

O host 10.10.10.20 (FS-FIN-01) enviou 2.29 GB em 12 fluxo(s) para o destino externo 203.0.113.66 (Amsterdam (VPS/hosting)/NL), fora do horário comercial. Limite configurado: 500.0 MB. Havendo dado pessoal, avaliar comunicação a ANPD (LGPD art. 48) e ao regulador.

**Recomendação:** Bloquear o destino, preservar evidências, acionar o plano de resposta a incidentes, implantar DLP/egress filtering e alertas de volume por host.

**Possíveis falsos positivos:** Backup em nuvem ou replicação legítima para provedor contratado - manter lista de destinos autorizados.

<details><summary>Evidências (12 de 12)</summary>

| Referência | Data/hora | Evento |
|---|---|---|
| `netflow.jsonl:1` | 10/12/2026 03:13:00 | `network-flow src=10.10.10.20:47541 dst=203.0.113.66:443 proto=TCP vlan=10 bytes=196596766 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `netflow.jsonl:2` | 10/12/2026 03:15:00 | `network-flow src=10.10.10.20:33401 dst=203.0.113.66:443 proto=TCP vlan=10 bytes=217432129 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `netflow.jsonl:3` | 10/12/2026 03:17:00 | `network-flow src=10.10.10.20:35980 dst=203.0.113.66:443 proto=TCP vlan=10 bytes=202551718 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `netflow.jsonl:4` | 10/12/2026 03:19:00 | `network-flow src=10.10.10.20:55968 dst=203.0.113.66:443 proto=TCP vlan=10 bytes=213081336 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `netflow.jsonl:5` | 10/12/2026 03:21:00 | `network-flow src=10.10.10.20:44106 dst=203.0.113.66:443 proto=TCP vlan=10 bytes=207397150 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `netflow.jsonl:6` | 10/12/2026 03:23:00 | `network-flow src=10.10.10.20:39012 dst=203.0.113.66:443 proto=TCP vlan=10 bytes=196896360 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `netflow.jsonl:7` | 10/12/2026 03:25:00 | `network-flow src=10.10.10.20:34423 dst=203.0.113.66:443 proto=TCP vlan=10 bytes=195170116 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `netflow.jsonl:8` | 10/12/2026 03:27:00 | `network-flow src=10.10.10.20:42946 dst=203.0.113.66:443 proto=TCP vlan=10 bytes=205366056 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `netflow.jsonl:9` | 10/12/2026 03:29:00 | `network-flow src=10.10.10.20:35791 dst=203.0.113.66:443 proto=TCP vlan=10 bytes=205692323 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `netflow.jsonl:10` | 10/12/2026 03:31:00 | `network-flow src=10.10.10.20:55345 dst=203.0.113.66:443 proto=TCP vlan=10 bytes=213750292 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `netflow.jsonl:11` | 10/12/2026 03:33:00 | `network-flow src=10.10.10.20:45715 dst=203.0.113.66:443 proto=TCP vlan=10 bytes=214626474 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `netflow.jsonl:12` | 10/12/2026 03:35:00 | `network-flow src=10.10.10.20:45215 dst=203.0.113.66:443 proto=TCP vlan=10 bytes=195389173 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |

</details>

### F-02 - Falha de segregação: VLAN não confiável alcança a rede interna

| | |
|---|---|
| Nível | **Crítico** (P4 x I5 = 20/25) |
| Categoria | Segurança de rede e perímetro |
| MITRE ATT&CK | T1599 Network Boundary Bridging - Defense Evasion |
| Cyber Kill Chain | Entrega (Delivery) |
| ISO/IEC 27001:2022 | A.8.22 Segregação de redes; A.8.20 Segurança de redes; A.8.21 Segurança dos serviços de rede |
| NIST CSF 2.0 | PR.IR-01, PR.PS-01 |
| Usuários | - |
| IPs | 10.10.10.10, 10.10.10.20, 10.10.99.23 |
| Ativos / MACs | 02:99:00:00:0b:ad |
| Janela | 10/12/2026 01:58:00 a 10/12/2026 01:59:00 |

3 conexão(oes) permitida(s) a partir da(s) VLAN(s) [99] para 10.10.10.20 (FS-FIN-01):445, 10.10.10.10 (DC-01):445. A rede de convidados nunca deveria alcancar servidores internos.

**Recomendação:** Corrigir a ACL inter-VLAN (negar por padrão a partir da VLAN de convidados), revisar regras com auditoria de firewall e validar com teste de segmentação.

**Possíveis falsos positivos:** Serviço explicitamente publicado para convidados (ex.: portal captive) - deve estar documentado.

<details><summary>Evidências (3 de 3)</summary>

| Referência | Data/hora | Evento |
|---|---|---|
| `firewall.log:7` | 10/12/2026 01:58:00 | `connection-allowed src=10.10.99.23:38835 mac=02:99:00:00:0b:ad dst=10.10.10.20:445 proto=TCP vlan=99 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `firewall.log:8` | 10/12/2026 01:58:20 | `connection-allowed src=10.10.99.23:44724 mac=02:99:00:00:0b:ad dst=10.10.10.20:445 proto=TCP vlan=99 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `firewall.log:9` | 10/12/2026 01:59:00 | `connection-allowed src=10.10.99.23:37076 mac=02:99:00:00:0b:ad dst=10.10.10.10:445 proto=TCP vlan=99 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |

</details>

### F-03 - Conta provavelmente comprometida por força bruta: fernanda.lima

| | |
|---|---|
| Nível | **Crítico** (P5 x I4 = 20/25) |
| Categoria | Credenciais e acesso |
| MITRE ATT&CK | T1110.001 Password Guessing + T1078 Valid Accounts - Credential Access |
| Cyber Kill Chain | Exploração (Exploitation) |
| ISO/IEC 27001:2022 | A.5.17 Informações de autenticação; A.8.5 Autenticação segura; A.8.16 Atividades de monitoramento |
| NIST CSF 2.0 | PR.AA-03, DE.CM-01, RS.MI-01 |
| Usuários | fernanda.lima |
| IPs | 172.16.50.5, 203.0.113.66 |
| Ativos / MACs | 02:77:aa:00:66:01, DESKTOP-K3V9QX |
| Janela | 10/12/2026 02:27:00 a 10/12/2026 02:31:40 |

14 falhas de autenticação da conta 'fernanda.lima' em 3 min, a partir de 203.0.113.66. Em seguida houve LOGIN BEM-SUCEDIDO a partir de 203.0.113.66 (Amsterdam (VPS/hosting)/NL): a conta deve ser tratada como comprometida.

**Recomendação:** Revogar sessões ativas, redefinir a senha, exigir MFA resistente a phishing (FIDO2) e investigar todas as ações da conta após o login suspeito.

**Possíveis falsos positivos:** Usuário que esqueceu a senha após troca recente; aplicativo com senha antiga em cache tentando reconectar.

<details><summary>Evidências (15 de 15)</summary>

| Referência | Data/hora | Evento |
|---|---|---|
| `auth.jsonl:11` | 10/12/2026 02:27:00 | `user-login user=fernanda.lima src=203.0.113.66:64379 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:12` | 10/12/2026 02:27:17 | `user-login user=fernanda.lima src=203.0.113.66:48013 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:13` | 10/12/2026 02:27:34 | `user-login user=fernanda.lima src=203.0.113.66:42390 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:14` | 10/12/2026 02:27:51 | `user-login user=fernanda.lima src=203.0.113.66:42557 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:15` | 10/12/2026 02:28:08 | `user-login user=fernanda.lima src=203.0.113.66:58807 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:16` | 10/12/2026 02:28:25 | `user-login user=fernanda.lima src=203.0.113.66:47233 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:17` | 10/12/2026 02:28:42 | `user-login user=fernanda.lima src=203.0.113.66:52636 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:18` | 10/12/2026 02:28:59 | `user-login user=fernanda.lima src=203.0.113.66:47134 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:19` | 10/12/2026 02:29:16 | `user-login user=fernanda.lima src=203.0.113.66:54209 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:20` | 10/12/2026 02:29:33 | `user-login user=fernanda.lima src=203.0.113.66:53614 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:21` | 10/12/2026 02:29:50 | `user-login user=fernanda.lima src=203.0.113.66:43952 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:22` | 10/12/2026 02:30:07 | `user-login user=fernanda.lima src=203.0.113.66:40864 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:23` | 10/12/2026 02:30:24 | `user-login user=fernanda.lima src=203.0.113.66:51537 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:24` | 10/12/2026 02:30:41 | `user-login user=fernanda.lima src=203.0.113.66:58864 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:25` | 10/12/2026 02:31:40 | `user-login user=fernanda.lima src=203.0.113.66:58268 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=SUCCESS` |

</details>

### F-04 - Movimentação lateral a partir de 10.10.200.14

| | |
|---|---|
| Nível | **Crítico** (P4 x I5 = 20/25) |
| Categoria | Movimentação lateral |
| MITRE ATT&CK | T1021.002 Remote Services: SMB/Windows Admin Shares - Lateral Movement |
| Cyber Kill Chain | Ações no objetivo (Actions on Objectives) |
| ISO/IEC 27001:2022 | A.8.22 Segregação de redes; A.8.20 Segurança de redes; A.8.16 Atividades de monitoramento |
| NIST CSF 2.0 | DE.CM-01, PR.IR-01, RS.MI-01 |
| Usuários | - |
| IPs | 10.10.10.10, 10.10.10.20, 10.10.10.30, 10.10.10.40, 10.10.10.50, 10.10.200.14, 10.10.30.11, 10.10.30.12 |
| Ativos / MACs | 02:1a:2b:32:00:05 |
| Janela | 10/12/2026 02:38:00 a 10/12/2026 02:43:00 |

O host 10.10.200.14 (cliente VPN) tentou administração remota em 7 hosts internos em até 30 min: 10.10.10.10 (DC-01), 10.10.10.20 (FS-FIN-01), 10.10.10.30 (APP-CORE-01), 10.10.10.40 (DB-CORE-01), 10.10.10.50 (BKP-01), 10.10.30.11 (WS-FIN-001), 10.10.30.12 (WS-FIN-002). 5 de 7 conexões foram permitidas.

**Recomendação:** Isolar o host de origem, bloquear SMB/RDP entre estações (microssegmentação), restringir administração remota a jump servers e investigar a conta em uso.

**Possíveis falsos positivos:** Ferramenta de inventário/antivirus corporativo varrendo compartilhamentos a partir de servidor conhecido.

<details><summary>Evidências (7 de 7)</summary>

| Referência | Data/hora | Evento |
|---|---|---|
| `firewall.log:34` | 10/12/2026 02:38:00 | `connection-allowed src=10.10.200.14:40427 mac=02:1a:2b:32:00:05 dst=10.10.10.10:445 proto=TCP vlan=200 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `firewall.log:35` | 10/12/2026 02:38:50 | `connection-allowed src=10.10.200.14:39744 mac=02:1a:2b:32:00:05 dst=10.10.10.20:445 proto=TCP vlan=200 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `firewall.log:36` | 10/12/2026 02:39:40 | `connection-allowed src=10.10.200.14:38139 mac=02:1a:2b:32:00:05 dst=10.10.10.30:445 proto=TCP vlan=200 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `firewall.log:37` | 10/12/2026 02:40:30 | `connection-allowed src=10.10.200.14:57118 mac=02:1a:2b:32:00:05 dst=10.10.10.40:445 proto=TCP vlan=200 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `firewall.log:38` | 10/12/2026 02:41:20 | `connection-allowed src=10.10.200.14:46265 mac=02:1a:2b:32:00:05 dst=10.10.10.50:445 proto=TCP vlan=200 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `firewall.log:39` | 10/12/2026 02:42:10 | `connection-denied src=10.10.200.14:55040 mac=02:1a:2b:32:00:05 dst=10.10.30.11:445 proto=TCP vlan=200 geo=Curitiba (sede - rede interna)/BR outcome=FAILURE` |
| `firewall.log:40` | 10/12/2026 02:43:00 | `connection-denied src=10.10.200.14:49834 mac=02:1a:2b:32:00:05 dst=10.10.30.12:445 proto=TCP vlan=200 geo=Curitiba (sede - rede interna)/BR outcome=FAILURE` |

</details>

### F-05 - Escalonamento de privilégio suspeito

| | |
|---|---|
| Nível | **Crítico** (P4 x I5 = 20/25) |
| Categoria | Gestão de identidades e privilégios |
| MITRE ATT&CK | T1098 Account Manipulation - Persistence / Privilege Escalation |
| Cyber Kill Chain | Instalação (Installation) |
| ISO/IEC 27001:2022 | A.8.2 Direitos de acesso privilegiado; A.5.18 Direitos de acesso; A.8.32 Gestão de mudancas |
| NIST CSF 2.0 | PR.AA-05, DE.CM-03 |
| Usuários | fernanda.lima, svc-backup |
| IPs | 10.10.200.14 |
| Ativos / MACs | - |
| Janela | 10/12/2026 02:55:00 a 10/12/2026 02:55:00 |

1 alteração(oes) de privilégio/conta: svc-backup -> fernanda.lima (privilege-grant: Usuário adicionado ao grupo 'Domain Admins' (EventID 4728)). Ao menos uma foi feita por conta de serviço ou fora do horário, sem evidência de mudança aprovada.

**Recomendação:** Reverter concessões sem chamado aprovado, exigir fluxo de aprovação (IGA/PAM) para grupos privilegiados, impedir login interativo de contas de serviço e fazer recertificação periódica de acessos.

**Possíveis falsos positivos:** Concessão legítima vinculada a GMUD/chamado aprovado.

<details><summary>Evidências (1 de 1)</summary>

| Referência | Data/hora | Evento |
|---|---|---|
| `auth.jsonl:27` | 10/12/2026 02:55:00 | `privilege-grant user=svc-backup target=fernanda.lima src=10.10.200.14:60339 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |

</details>

### F-06 - Limpeza/desativação de trilha de auditoria

| | |
|---|---|
| Nível | **Crítico** (P5 x I4 = 20/25) |
| Categoria | Integridade de logs |
| MITRE ATT&CK | T1070.001 Indicator Removal: Clear Windows Event Logs - Defense Evasion |
| Cyber Kill Chain | Ações no objetivo (Actions on Objectives) |
| ISO/IEC 27001:2022 | A.8.15 Registro de logs; A.8.16 Atividades de monitoramento; A.5.28 Coleta de evidências |
| NIST CSF 2.0 | PR.PS-04, DE.CM-09 |
| Usuários | svc-backup |
| IPs | 10.10.200.14 |
| Ativos / MACs | - |
| Janela | 10/12/2026 03:50:00 a 10/12/2026 03:50:00 |

1 evento(s) de limpeza ou desativação de logs, o primeiro por 'svc-backup' em dc-01. Apagar a trilha de auditoria e típico da fase final de um ataque.

**Recomendação:** Enviar logs em tempo real para repositório imutável (WORM/SIEM), restringir o direito de limpar logs, preservar evidências e abrir incidente.

**Possíveis falsos positivos:** Rotação de logs automatizada mal configurada (confirmar origem da ação).

<details><summary>Evidências (1 de 1)</summary>

| Referência | Data/hora | Evento |
|---|---|---|
| `auth.jsonl:28` | 10/12/2026 03:50:00 | `audit-log-cleared user=svc-backup src=10.10.200.14:49312 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |

</details>

### F-07 - Dispositivos não inventariados na rede (3)

| | |
|---|---|
| Nível | **Alto** (P4 x I4 = 16/25) |
| Categoria | Gestão de ativos |
| MITRE ATT&CK | T1200 Hardware Additions - Initial Access |
| Cyber Kill Chain | Entrega (Delivery) |
| ISO/IEC 27001:2022 | A.5.9 Inventário de informações e outros ativos associados; A.8.1 Dispositivos endpoint do usuário; A.8.20 Segurança de redes |
| NIST CSF 2.0 | ID.AM-01, DE.CM-01 |
| Usuários | aline.rocha, bruno.alves, camila.ribeiro, diego.martins, elisa.carvalho, fernanda.lima, joao.pereira, marcos.vieira, natalia.moura, otavio.ramos, rafael.dias, roberto.nogueira |
| IPs | 10.10.10.10, 10.10.10.20, 10.10.10.40, 10.10.30.15, 10.10.99.23, 172.16.50.5, 192.0.2.44, 203.0.113.66 |
| Ativos / MACs | 02:55:10:00:00:44, 02:77:aa:00:66:01, 02:99:00:00:0b:ad, DESKTOP-7Q2K9LM, DESKTOP-K3V9QX, NB-ROB-PESSOAL |
| Janela | 10/12/2026 01:52:00 a 10/12/2026 09:40:01 |

3 endereço(s) MAC sem registro no inventário: 02:55:10:00:00:44 (NB-ROB-PESSOAL, IP 192.0.2.44); 02:77:aa:00:66:01 (DESKTOP-K3V9QX, IP 203.0.113.66); 02:99:00:00:0b:ad (DESKTOP-7Q2K9LM, IP 10.10.99.23/10.10.30.15, VLAN 99/30). Ao menos um deles AUTENTICOU com sucesso em conta corporativa.

**Recomendação:** Implantar NAC/802.1X para bloquear dispositivos não registrados, conciliar o inventário (CMDB) com o DHCP semanalmente e verificar fisicamente os dispositivos.

**Possíveis falsos positivos:** Equipamento novo ainda não cadastrado; MAC aleatório (privacidade) de celulares na rede de convidados.

<details><summary>Evidências (25 de 35)</summary>

| Referência | Data/hora | Evento |
|---|---|---|
| `dhcp.log:1` | 10/12/2026 01:52:00 | `dhcp-discover mac=02:99:00:00:0b:ad vlan=99 outcome=UNKNOWN` |
| `dhcp.log:2` | 10/12/2026 01:52:01 | `dhcp-ack src=10.10.99.23 mac=02:99:00:00:0b:ad vlan=99 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `firewall.log:7` | 10/12/2026 01:58:00 | `connection-allowed src=10.10.99.23:38835 mac=02:99:00:00:0b:ad dst=10.10.10.20:445 proto=TCP vlan=99 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `firewall.log:8` | 10/12/2026 01:58:20 | `connection-allowed src=10.10.99.23:44724 mac=02:99:00:00:0b:ad dst=10.10.10.20:445 proto=TCP vlan=99 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `firewall.log:9` | 10/12/2026 01:59:00 | `connection-allowed src=10.10.99.23:37076 mac=02:99:00:00:0b:ad dst=10.10.10.10:445 proto=TCP vlan=99 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `firewall.log:10` | 10/12/2026 02:00:00 | `connection-denied src=10.10.99.23:43551 mac=02:99:00:00:0b:ad dst=10.10.10.40:1433 proto=TCP vlan=99 geo=Curitiba (sede - rede interna)/BR outcome=FAILURE` |
| `auth.jsonl:1` | 10/12/2026 02:20:00 | `user-login user=joao.pereira src=203.0.113.66:41257 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:2` | 10/12/2026 02:20:37 | `user-login user=aline.rocha src=203.0.113.66:52601 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:3` | 10/12/2026 02:21:14 | `user-login user=bruno.alves src=203.0.113.66:47501 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:4` | 10/12/2026 02:21:51 | `user-login user=camila.ribeiro src=203.0.113.66:44920 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:5` | 10/12/2026 02:22:28 | `user-login user=diego.martins src=203.0.113.66:55970 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:6` | 10/12/2026 02:23:05 | `user-login user=elisa.carvalho src=203.0.113.66:44435 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:7` | 10/12/2026 02:23:42 | `user-login user=marcos.vieira src=203.0.113.66:51900 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:8` | 10/12/2026 02:24:19 | `user-login user=natalia.moura src=203.0.113.66:60367 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:9` | 10/12/2026 02:24:56 | `user-login user=otavio.ramos src=203.0.113.66:63773 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:10` | 10/12/2026 02:25:33 | `user-login user=rafael.dias src=203.0.113.66:63114 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:11` | 10/12/2026 02:27:00 | `user-login user=fernanda.lima src=203.0.113.66:64379 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:12` | 10/12/2026 02:27:17 | `user-login user=fernanda.lima src=203.0.113.66:48013 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:13` | 10/12/2026 02:27:34 | `user-login user=fernanda.lima src=203.0.113.66:42390 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:14` | 10/12/2026 02:27:51 | `user-login user=fernanda.lima src=203.0.113.66:42557 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:15` | 10/12/2026 02:28:08 | `user-login user=fernanda.lima src=203.0.113.66:58807 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:16` | 10/12/2026 02:28:25 | `user-login user=fernanda.lima src=203.0.113.66:47233 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:17` | 10/12/2026 02:28:42 | `user-login user=fernanda.lima src=203.0.113.66:52636 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:18` | 10/12/2026 02:28:59 | `user-login user=fernanda.lima src=203.0.113.66:47134 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:19` | 10/12/2026 02:29:16 | `user-login user=fernanda.lima src=203.0.113.66:54209 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |

</details>

### F-08 - Serviço RDP exposto a internet em 172.16.50.20 (JUMP-RDP-01)

| | |
|---|---|
| Nível | **Alto** (P4 x I4 = 16/25) |
| Categoria | Segurança de rede e perímetro |
| MITRE ATT&CK | T1133 External Remote Services - Initial Access |
| Cyber Kill Chain | Entrega (Delivery) |
| ISO/IEC 27001:2022 | A.8.20 Segurança de redes; A.8.21 Segurança dos serviços de rede; A.8.22 Segregação de redes |
| NIST CSF 2.0 | PR.IR-01, PR.PS-01, ID.RA-01 |
| Usuários | - |
| IPs | 172.16.50.20, 203.0.113.66 |
| Ativos / MACs | 02:00:5e:00:00:01, 172.16.50.20:3389 |
| Janela | 10/12/2026 02:11:24 a 10/12/2026 02:15:15 |

6 conexões TCP aceitas de 1 origem(ns) externa(s) para 172.16.50.20 (JUMP-RDP-01) porta 3389 (RDP). Serviços de administração remota expostos são um dos principais vetores de ransomware.

**Recomendação:** Remover a regra de públicação direta; acesso administrativo somente via VPN com MFA/ZTNA e bastion com PAM (gravação de sessão). Recertificar regras de firewall periodicamente.

**Possíveis falsos positivos:** Nenhum aceitável para administração remota direta pela internet.

<details><summary>Evidências (6 de 6)</summary>

| Referência | Data/hora | Evento |
|---|---|---|
| `firewall.log:23` | 10/12/2026 02:11:24 | `connection-allowed src=203.0.113.66:49011 mac=02:00:5e:00:00:01 dst=172.16.50.20:3389 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=SUCCESS` |
| `firewall.log:27` | 10/12/2026 02:12:00 | `connection-allowed src=203.0.113.66:35561 mac=02:00:5e:00:00:01 dst=172.16.50.20:3389 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=SUCCESS` |
| `firewall.log:28` | 10/12/2026 02:13:00 | `connection-allowed src=203.0.113.66:49719 mac=02:00:5e:00:00:01 dst=172.16.50.20:3389 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=SUCCESS` |
| `firewall.log:29` | 10/12/2026 02:13:45 | `connection-allowed src=203.0.113.66:35384 mac=02:00:5e:00:00:01 dst=172.16.50.20:3389 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=SUCCESS` |
| `firewall.log:32` | 10/12/2026 02:14:30 | `connection-allowed src=203.0.113.66:40290 mac=02:00:5e:00:00:01 dst=172.16.50.20:3389 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=SUCCESS` |
| `firewall.log:33` | 10/12/2026 02:15:15 | `connection-allowed src=203.0.113.66:52115 mac=02:00:5e:00:00:01 dst=172.16.50.20:3389 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=SUCCESS` |

</details>

### F-09 - Viagem impossível na conta fernanda.lima

| | |
|---|---|
| Nível | **Alto** (P4 x I4 = 16/25) |
| Categoria | Credenciais e acesso |
| MITRE ATT&CK | T1078 Valid Accounts - Initial Access |
| Cyber Kill Chain | Exploração (Exploitation) |
| ISO/IEC 27001:2022 | A.8.16 Atividades de monitoramento; A.8.5 Autenticação segura; A.5.17 Informações de autenticação |
| NIST CSF 2.0 | DE.AE-02, DE.CM-01, PR.AA-03 |
| Usuários | fernanda.lima |
| IPs | 10.10.20.11, 172.16.50.5, 203.0.113.66 |
| Ativos / MACs | 02:1a:2b:14:00:0b, 02:77:aa:00:66:01, DESKTOP-K3V9QX, WS-ATD-001 |
| Janela | 10/12/2026 02:31:40 a 10/12/2026 08:24:34 |

Login de 'fernanda.lima' em Amsterdam (VPS/hosting)/NL (203.0.113.66) e, 352 min depois, em Curitiba (sede - rede interna)/BR (10.10.20.11): 10118 km, o que exigiria 1720 km/h (limite 900 km/h). Indica credencial usada por terceiro ou sessão sequestrada.

**Recomendação:** Confirmar com o usuário por canal independente, revogar sessões e tokens, redefinir credenciais e aplicar acesso condicional por geolocalização.

**Possíveis falsos positivos:** Uso de VPN pessoal/proxy, ou base GeoIP imprecisa para o provedor.

<details><summary>Evidências (2 de 2)</summary>

| Referência | Data/hora | Evento |
|---|---|---|
| `auth.jsonl:25` | 10/12/2026 02:31:40 | `user-login user=fernanda.lima src=203.0.113.66:58268 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=SUCCESS` |
| `auth.jsonl:40` | 10/12/2026 08:24:34 | `user-login user=fernanda.lima src=10.10.20.11:56916 mac=02:1a:2b:14:00:0b geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |

</details>

### F-10 - Viagem impossível na conta roberto.nogueira

| | |
|---|---|
| Nível | **Alto** (P4 x I4 = 16/25) |
| Categoria | Credenciais e acesso |
| MITRE ATT&CK | T1078 Valid Accounts - Initial Access |
| Cyber Kill Chain | Exploração (Exploitation) |
| ISO/IEC 27001:2022 | A.8.16 Atividades de monitoramento; A.8.5 Autenticação segura; A.5.17 Informações de autenticação |
| NIST CSF 2.0 | DE.AE-02, DE.CM-01, PR.AA-03 |
| Usuários | roberto.nogueira |
| IPs | 10.10.30.11, 172.16.50.5, 192.0.2.44 |
| Ativos / MACs | 02:1a:2b:1e:00:0b, 02:55:10:00:00:44, NB-ROB-PESSOAL, WS-FIN-001 |
| Janela | 10/12/2026 09:09:08 a 10/12/2026 09:40:01 |

Login de 'roberto.nogueira' em Curitiba (sede - rede interna)/BR (10.10.30.11) e, 30 min depois, em Lisboa/PT (192.0.2.44): 8265 km, o que exigiria 16057 km/h (limite 900 km/h). Indica credencial usada por terceiro ou sessão sequestrada.

**Recomendação:** Confirmar com o usuário por canal independente, revogar sessões e tokens, redefinir credenciais e aplicar acesso condicional por geolocalização.

**Possíveis falsos positivos:** Uso de VPN pessoal/proxy, ou base GeoIP imprecisa para o provedor.

<details><summary>Evidências (2 de 2)</summary>

| Referência | Data/hora | Evento |
|---|---|---|
| `auth.jsonl:53` | 10/12/2026 09:09:08 | `user-login user=roberto.nogueira src=10.10.30.11:40805 mac=02:1a:2b:1e:00:0b geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `auth.jsonl:54` | 10/12/2026 09:40:01 | `user-login user=roberto.nogueira src=192.0.2.44:44722 mac=02:55:10:00:00:44 dst=172.16.50.5:443 proto=TCP geo=Lisboa/PT outcome=SUCCESS` |

</details>

### F-11 - Varredura de portas externa a partir de 203.0.113.66

| | |
|---|---|
| Nível | **Alto** (P4 x I3 = 12/25) |
| Categoria | Reconhecimento e descoberta |
| MITRE ATT&CK | T1595.001 Active Scanning: Scanning IP Blocks - Reconnaissance |
| Cyber Kill Chain | Reconhecimento (Reconnaissance) |
| ISO/IEC 27001:2022 | A.8.20 Segurança de redes; A.8.16 Atividades de monitoramento; A.8.8 Gestão de vulnerabilidades técnicas |
| NIST CSF 2.0 | DE.CM-01, ID.RA-01 |
| Usuários | - |
| IPs | 172.16.50.10, 172.16.50.20, 203.0.113.66 |
| Ativos / MACs | 02:00:5e:00:00:01 |
| Janela | 10/12/2026 02:10:00 a 10/12/2026 02:11:45 |

A origem 203.0.113.66 testou 16 portas distintas (21, 22, 23, 25, 53, 80, 110, 143, 443, 445, 1433, 3306, 3389, 5900, 8080, 8443) em 172.16.50.10 (WEB-01), 172.16.50.20 (JUMP-RDP-01) dentro de 5 min: 15 bloqueadas e 1 permitidas pelo firewall. As portas permitidas indicam superficie de ataque exposta.

**Recomendação:** Bloquear a origem (lista de bloqueio/IPS), revisar as regras que permitiram portas e reduzir a superficie exposta ao mínimo necessário.

**Possíveis falsos positivos:** Scanner de vulnerabilidades autorizado (janela de pentest) - manter lista de origens autorizadas.

<details><summary>Evidências (16 de 16)</summary>

| Referência | Data/hora | Evento |
|---|---|---|
| `firewall.log:11` | 10/12/2026 02:10:00 | `connection-denied src=203.0.113.66:38706 mac=02:00:5e:00:00:01 dst=172.16.50.20:21 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `firewall.log:12` | 10/12/2026 02:10:07 | `connection-denied src=203.0.113.66:59979 mac=02:00:5e:00:00:01 dst=172.16.50.10:22 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `firewall.log:13` | 10/12/2026 02:10:14 | `connection-denied src=203.0.113.66:48578 mac=02:00:5e:00:00:01 dst=172.16.50.20:23 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `firewall.log:14` | 10/12/2026 02:10:21 | `connection-denied src=203.0.113.66:49723 mac=02:00:5e:00:00:01 dst=172.16.50.10:25 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `firewall.log:15` | 10/12/2026 02:10:28 | `connection-denied src=203.0.113.66:54619 mac=02:00:5e:00:00:01 dst=172.16.50.20:53 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `firewall.log:16` | 10/12/2026 02:10:35 | `connection-denied src=203.0.113.66:36544 mac=02:00:5e:00:00:01 dst=172.16.50.10:80 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `firewall.log:17` | 10/12/2026 02:10:42 | `connection-denied src=203.0.113.66:41464 mac=02:00:5e:00:00:01 dst=172.16.50.20:110 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `firewall.log:18` | 10/12/2026 02:10:49 | `connection-denied src=203.0.113.66:52613 mac=02:00:5e:00:00:01 dst=172.16.50.10:143 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `firewall.log:19` | 10/12/2026 02:10:56 | `connection-denied src=203.0.113.66:52812 mac=02:00:5e:00:00:01 dst=172.16.50.20:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `firewall.log:20` | 10/12/2026 02:11:03 | `connection-denied src=203.0.113.66:55738 mac=02:00:5e:00:00:01 dst=172.16.50.10:445 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `firewall.log:21` | 10/12/2026 02:11:10 | `connection-denied src=203.0.113.66:39924 mac=02:00:5e:00:00:01 dst=172.16.50.20:1433 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `firewall.log:22` | 10/12/2026 02:11:17 | `connection-denied src=203.0.113.66:54023 mac=02:00:5e:00:00:01 dst=172.16.50.10:3306 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `firewall.log:23` | 10/12/2026 02:11:24 | `connection-allowed src=203.0.113.66:49011 mac=02:00:5e:00:00:01 dst=172.16.50.20:3389 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=SUCCESS` |
| `firewall.log:24` | 10/12/2026 02:11:31 | `connection-denied src=203.0.113.66:50868 mac=02:00:5e:00:00:01 dst=172.16.50.10:5900 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `firewall.log:25` | 10/12/2026 02:11:38 | `connection-denied src=203.0.113.66:59402 mac=02:00:5e:00:00:01 dst=172.16.50.20:8080 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `firewall.log:26` | 10/12/2026 02:11:45 | `connection-denied src=203.0.113.66:49804 mac=02:00:5e:00:00:01 dst=172.16.50.10:8443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |

</details>

### F-12 - Password spraying a partir de 203.0.113.66

| | |
|---|---|
| Nível | **Alto** (P4 x I3 = 12/25) |
| Categoria | Credenciais e acesso |
| MITRE ATT&CK | T1110.003 Password Spraying - Credential Access |
| Cyber Kill Chain | Exploração (Exploitation) |
| ISO/IEC 27001:2022 | A.5.17 Informações de autenticação; A.8.5 Autenticação segura; A.8.20 Segurança de redes |
| NIST CSF 2.0 | PR.AA-03, DE.CM-01, DE.AE-02 |
| Usuários | aline.rocha, bruno.alves, camila.ribeiro, diego.martins, elisa.carvalho, fernanda.lima, joao.pereira, marcos.vieira, natalia.moura, otavio.ramos, rafael.dias |
| IPs | 172.16.50.5, 203.0.113.66 |
| Ativos / MACs | 02:77:aa:00:66:01, DESKTOP-K3V9QX |
| Janela | 10/12/2026 02:20:00 a 10/12/2026 02:27:00 |

A origem 203.0.113.66 (Amsterdam (VPS/hosting)/NL) falhou a autenticação contra 11 contas distintas dentro de 30 min - padrão clássico de spraying (uma senha comum testada em muitas contas).

**Recomendação:** Bloquear a origem no perímetro/WAF, aplicar limite de tentativas por IP, exigir MFA em todos os acessos externos e proibir senhas comuns (lista de senhas vazadas).

**Possíveis falsos positivos:** Proxy/NAT corporativo concentrando vários usuários legitimos atras do mesmo IP.

<details><summary>Evidências (11 de 11)</summary>

| Referência | Data/hora | Evento |
|---|---|---|
| `auth.jsonl:1` | 10/12/2026 02:20:00 | `user-login user=joao.pereira src=203.0.113.66:41257 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:2` | 10/12/2026 02:20:37 | `user-login user=aline.rocha src=203.0.113.66:52601 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:3` | 10/12/2026 02:21:14 | `user-login user=bruno.alves src=203.0.113.66:47501 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:4` | 10/12/2026 02:21:51 | `user-login user=camila.ribeiro src=203.0.113.66:44920 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:5` | 10/12/2026 02:22:28 | `user-login user=diego.martins src=203.0.113.66:55970 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:6` | 10/12/2026 02:23:05 | `user-login user=elisa.carvalho src=203.0.113.66:44435 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:7` | 10/12/2026 02:23:42 | `user-login user=marcos.vieira src=203.0.113.66:51900 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:8` | 10/12/2026 02:24:19 | `user-login user=natalia.moura src=203.0.113.66:60367 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:9` | 10/12/2026 02:24:56 | `user-login user=otavio.ramos src=203.0.113.66:63773 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:10` | 10/12/2026 02:25:33 | `user-login user=rafael.dias src=203.0.113.66:63114 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |
| `auth.jsonl:11` | 10/12/2026 02:27:00 | `user-login user=fernanda.lima src=203.0.113.66:64379 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=FAILURE` |

</details>

### F-13 - Acessos fora do horário comercial (3)

| | |
|---|---|
| Nível | **Alto** (P4 x I3 = 12/25) |
| Categoria | Credenciais e acesso |
| MITRE ATT&CK | T1078 Valid Accounts - Initial Access / Persistence |
| Cyber Kill Chain | Exploração (Exploitation) |
| ISO/IEC 27001:2022 | A.8.16 Atividades de monitoramento; A.5.15 Controle de acesso; A.8.2 Direitos de acesso privilegiado |
| NIST CSF 2.0 | DE.CM-03, PR.AA-05 |
| Usuários | fernanda.lima, marina.souza, svc-backup |
| IPs | 10.10.200.14, 10.10.40.11, 172.16.50.5, 203.0.113.66 |
| Ativos / MACs | 02:1a:2b:28:00:0b, 02:77:aa:00:66:01, DESKTOP-K3V9QX, WS-TI-001 |
| Janela | 10/12/2026 02:31:40 a 10/12/2026 22:10:00 |

3 login(s) bem-sucedido(s) fora do expediente (7h-20h, America/Sao_Paulo), incluindo conta de serviço/privilegiada: fernanda.lima as 10/12 02:31 de 203.0.113.66; svc-backup as 10/12 02:52 de 10.10.200.14; marina.souza as 10/12 22:10 de 10.10.40.11.

**Recomendação:** Validar cada acesso com o gestor (plantão ou janela de mudança aprovada?), restringir horário de login por perfil e alertar o SOC em tempo real para contas privilegiadas.

**Possíveis falsos positivos:** Plantão, janela de manutenção aprovada (GMUD) ou colaborador em outro fuso.

<details><summary>Evidências (3 de 3)</summary>

| Referência | Data/hora | Evento |
|---|---|---|
| `auth.jsonl:25` | 10/12/2026 02:31:40 | `user-login user=fernanda.lima src=203.0.113.66:58268 mac=02:77:aa:00:66:01 dst=172.16.50.5:443 proto=TCP geo=Amsterdam (VPS/hosting)/NL outcome=SUCCESS` |
| `auth.jsonl:26` | 10/12/2026 02:52:00 | `user-login user=svc-backup src=10.10.200.14:61399 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `auth.jsonl:79` | 10/12/2026 22:10:00 | `user-login user=marina.souza src=10.10.40.11:42506 mac=02:1a:2b:28:00:0b geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |

</details>

### F-14 - Conflito IP x MAC em 10.10.30.15 (WS-FIN-005) (possível ARP spoofing)

| | |
|---|---|
| Nível | **Alto** (P4 x I3 = 12/25) |
| Categoria | Segurança de rede e perímetro |
| MITRE ATT&CK | T1557.002 Adversary-in-the-Middle: ARP Cache Poisoning - Credential Access / Collection |
| Cyber Kill Chain | Exploração (Exploitation) |
| ISO/IEC 27001:2022 | A.8.20 Segurança de redes; A.8.22 Segregação de redes; A.5.9 Inventário de ativos |
| NIST CSF 2.0 | DE.CM-01, PR.IR-01 |
| Usuários | - |
| IPs | 10.10.10.20, 10.10.30.15 |
| Ativos / MACs | 02:99:00:00:0b:ad |
| Janela | 10/12/2026 03:05:00 a 10/12/2026 03:06:00 |

O IP 10.10.30.15 foi observado com 2 endereços MAC distintos: 02:1a:2b:1e:00:0f, 02:99:00:00:0b:ad. O inventário registra 02:1a:2b:1e:00:0f (WS-FIN-005). Um host respondendo pelo IP de outro permite interceptar tráfego (MITM).

**Recomendação:** Habilitar DHCP snooping + Dynamic ARP Inspection e port security nos switches, localizar a porta física do MAC divergente e isola-la.

**Possíveis falsos positivos:** Troca de placa de rede sem atualização do inventário; cluster com IP virtual (VRRP/HSRP).

<details><summary>Evidências (3 de 3)</summary>

| Referência | Data/hora | Evento |
|---|---|---|
| `firewall.log:42` | 10/12/2026 03:05:00 | `connection-denied src=10.10.30.15:52208 mac=02:99:00:00:0b:ad dst=10.10.10.20:445 proto=TCP vlan=30 geo=Curitiba (sede - rede interna)/BR outcome=FAILURE` |
| `firewall.log:43` | 10/12/2026 03:05:30 | `connection-allowed src=10.10.30.15:54937 mac=02:99:00:00:0b:ad dst=10.10.10.20:445 proto=TCP vlan=30 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |
| `firewall.log:44` | 10/12/2026 03:06:00 | `connection-allowed src=10.10.30.15:59367 mac=02:99:00:00:0b:ad dst=10.10.10.20:445 proto=TCP vlan=30 geo=Curitiba (sede - rede interna)/BR outcome=SUCCESS` |

</details>

### F-15 - Registros de log ilegíveis ou incompletos (2)

| | |
|---|---|
| Nível | **Baixo** (P2 x I2 = 4/25) |
| Categoria | Integridade de logs |
| MITRE ATT&CK | T1562.006 Impair Defenses: Indicator Blocking - Defense Evasion |
| Cyber Kill Chain | Transversal (monitoramento) |
| ISO/IEC 27001:2022 | A.8.15 Registro de logs; A.8.17 Sincronização do relógio |
| NIST CSF 2.0 | PR.PS-04, DE.CM-09 |
| Usuários | - |
| IPs | - |
| Ativos / MACs | firewall.log |
| Janela | - a - |

2 de 444 linhas não puderam ser interpretadas: firewall.log:30 (campos obrigatórios ausentes (SRC/DST/PROTO) - linha truncada?); firewall.log:31 (campos obrigatórios ausentes (SRC/DST/PROTO) - linha truncada?). Linhas truncadas ou fora do padrão criam pontos cegos e podem indicar falha no coletor ou adulteração.

**Recomendação:** Padronizar o formato no coletor (syslog RFC 5424/JSON), monitorar a taxa de parsing como KRI e alertar quando uma fonte parar de enviar logs.

**Possíveis falsos positivos:** Mudança de versão do equipamento alterando o formato do log.

## 6. Plano de ação (5W2H)

| ID | Achado | Prioridade | O que | Quem | Até quando | Como | Quanto | Status |
|---|---|---|---|---|---|---|---|---|
| AP-01 | F-01 | Crítico | Bloquear o destino, preservar evidências, acionar o plano de resposta a incidentes, implantar DLP/egress filtering e alertas de volume por host. | SOC + Resposta a Incidentes + DPO | 2026-12-12 | 1) Bloquear destino; 2) preservar evidências; 3) avaliar notificação LGPD/regulador; 4) DLP. | Alto (semanas) | ABERTO |
| AP-02 | F-02 | Crítico | Corrigir a ACL inter-VLAN (negar por padrão a partir da VLAN de convidados), revisar regras com auditoria de firewall e validar com teste de segmentação. | Infraestrutura de Rede | 2026-12-12 | 1) Corrigir ACL inter-VLAN (deny by default); 2) teste de segmentação; 3) revisão de regras. | Baixo (dias) | ABERTO |
| AP-03 | F-03 | Crítico | Revogar sessões ativas, redefinir a senha, exigir MFA resistente a phishing (FIDO2) e investigar todas as ações da conta após o login suspeito. | IAM + SOC | 2026-12-12 | 1) Revogar sessões e tokens; 2) redefinir senha; 3) habilitar MFA FIDO2; 4) revisar ações pos-login. | Baixo (horas) | ABERTO |
| AP-04 | F-04 | Crítico | Isolar o host de origem, bloquear SMB/RDP entre estações (microssegmentação), restringir administração remota a jump servers e investigar a conta em uso. | SOC + Infraestrutura de Rede | 2026-12-12 | 1) Isolar host de origem (EDR); 2) bloquear SMB/RDP entre estações; 3) jump server obrigatório. | Médio (dias) | ABERTO |
| AP-05 | F-05 | Crítico | Reverter concessões sem chamado aprovado, exigir fluxo de aprovação (IGA/PAM) para grupos privilegiados, impedir login interativo de contas de serviço e fazer recertificação periódica de acessos. | IAM + Governança de Acessos | 2026-12-12 | 1) Reverter concessões sem chamado; 2) fluxo de aprovação IGA/PAM; 3) recertificação trimestral. | Médio (semanas) | ABERTO |
| AP-06 | F-06 | Crítico | Enviar logs em tempo real para repositório imutável (WORM/SIEM), restringir o direito de limpar logs, preservar evidências e abrir incidente. | SOC + Resposta a Incidentes | 2026-12-12 | 1) Preservar evidências; 2) abrir incidente; 3) envio de logs para SIEM imutável (WORM). | Médio (dias) | ABERTO |
| AP-07 | F-07 | Alto | Implantar NAC/802.1X para bloquear dispositivos não registrados, conciliar o inventário (CMDB) com o DHCP semanalmente e verificar fisicamente os dispositivos. | Gestão de Ativos + Infraestrutura de Rede | 2026-12-18 | 1) Identificar e remover dispositivos; 2) conciliar CMDB x DHCP; 3) NAC/802.1X. | Alto (semanas) | ABERTO |
| AP-08 | F-08 | Alto | Remover a regra de públicação direta; acesso administrativo somente via VPN com MFA/ZTNA e bastion com PAM (gravação de sessão). Recertificar regras de firewall periodicamente. | Infraestrutura de Rede + Arquitetura de Segurança | 2026-12-18 | 1) Remover NAT/regra pública; 2) publicar via VPN+MFA ou ZTNA; 3) bastion com PAM e gravação. | Médio (dias) | ABERTO |
| AP-09 | F-09 | Alto | Confirmar com o usuário por canal independente, revogar sessões e tokens, redefinir credenciais e aplicar acesso condicional por geolocalização. | IAM + SOC | 2026-12-18 | 1) Validar com o usuário; 2) revogar sessões; 3) acesso condicional por geolocalização. | Baixo (horas) | ABERTO |
| AP-10 | F-10 | Alto | Confirmar com o usuário por canal independente, revogar sessões e tokens, redefinir credenciais e aplicar acesso condicional por geolocalização. | IAM + SOC | 2026-12-18 | 1) Validar com o usuário; 2) revogar sessões; 3) acesso condicional por geolocalização. | Baixo (horas) | ABERTO |
| AP-11 | F-11 | Alto | Bloquear a origem (lista de bloqueio/IPS), revisar as regras que permitiram portas e reduzir a superficie exposta ao mínimo necessário. | Infraestrutura de Rede | 2026-12-18 | 1) Bloquear a origem no IPS; 2) revisar portas expostas; 3) agendar varredura de vulnerabilidades. | Baixo (horas) | ABERTO |
| AP-12 | F-12 | Alto | Bloquear a origem no perímetro/WAF, aplicar limite de tentativas por IP, exigir MFA em todos os acessos externos e proibir senhas comuns (lista de senhas vazadas). | SOC + Infraestrutura de Rede | 2026-12-18 | 1) Bloquear IP no firewall/WAF; 2) rate limit por IP no IdP; 3) bloquear senhas vazadas. | Baixo (horas) | ABERTO |
| AP-13 | F-13 | Alto | Validar cada acesso com o gestor (plantão ou janela de mudança aprovada?), restringir horário de login por perfil e alertar o SOC em tempo real para contas privilegiadas. | Gestores de área + IAM | 2026-12-18 | 1) Validar cada acesso com o gestor; 2) restringir horário por perfil; 3) alerta em tempo real. | Baixo (dias) | ABERTO |
| AP-14 | F-14 | Alto | Habilitar DHCP snooping + Dynamic ARP Inspection e port security nos switches, localizar a porta física do MAC divergente e isola-la. | Infraestrutura de Rede | 2026-12-18 | 1) Localizar porta do MAC divergente; 2) DHCP snooping + DAI; 3) port security. | Médio (dias) | ABERTO |
| AP-15 | F-15 | Baixo | Padronizar o formato no coletor (syslog RFC 5424/JSON), monitorar a taxa de parsing como KRI e alertar quando uma fonte parar de enviar logs. | Engenharia de SIEM/Logs | 2027-03-11 | 1) Corrigir parser/coletor; 2) monitorar taxa de parsing; 3) alerta de fonte silenciosa. | Baixo (dias) | ABERTO |

## 7. Linha do tempo

| Data/hora | Achado | Nível | Fase da Kill Chain | Evento |
|---|---|---|---|---|
| 10/12/2026 01:52:00 | F-07 | Alto | Entrega (Delivery) | Início: Dispositivos não inventariados na rede (3) |
| 10/12/2026 01:58:00 | F-02 | Crítico | Entrega (Delivery) | Início: Falha de segregação: VLAN não confiável alcança a rede interna |
| 10/12/2026 01:59:00 | F-02 | Crítico | Entrega (Delivery) | Última evidência: Falha de segregação: VLAN não confiável alcança a rede interna |
| 10/12/2026 02:10:00 | F-11 | Alto | Reconhecimento (Reconnaissance) | Início: Varredura de portas externa a partir de 203.0.113.66 |
| 10/12/2026 02:11:24 | F-08 | Alto | Entrega (Delivery) | Início: Serviço RDP exposto a internet em 172.16.50.20 (JUMP-RDP-01) |
| 10/12/2026 02:11:45 | F-11 | Alto | Reconhecimento (Reconnaissance) | Última evidência: Varredura de portas externa a partir de 203.0.113.66 |
| 10/12/2026 02:15:15 | F-08 | Alto | Entrega (Delivery) | Última evidência: Serviço RDP exposto a internet em 172.16.50.20 (JUMP-RDP-01) |
| 10/12/2026 02:20:00 | F-12 | Alto | Exploração (Exploitation) | Início: Password spraying a partir de 203.0.113.66 |
| 10/12/2026 02:27:00 | F-03 | Crítico | Exploração (Exploitation) | Início: Conta provavelmente comprometida por força bruta: fernanda.lima |
| 10/12/2026 02:27:00 | F-12 | Alto | Exploração (Exploitation) | Última evidência: Password spraying a partir de 203.0.113.66 |
| 10/12/2026 02:31:40 | F-03 | Crítico | Exploração (Exploitation) | Última evidência: Conta provavelmente comprometida por força bruta: fernanda.lima |
| 10/12/2026 02:31:40 | F-09 | Alto | Exploração (Exploitation) | Início: Viagem impossível na conta fernanda.lima |
| 10/12/2026 02:31:40 | F-13 | Alto | Exploração (Exploitation) | Início: Acessos fora do horário comercial (3) |
| 10/12/2026 02:38:00 | F-04 | Crítico | Ações no objetivo (Actions on Objectives) | Início: Movimentação lateral a partir de 10.10.200.14 |
| 10/12/2026 02:43:00 | F-04 | Crítico | Ações no objetivo (Actions on Objectives) | Última evidência: Movimentação lateral a partir de 10.10.200.14 |
| 10/12/2026 02:55:00 | F-05 | Crítico | Instalação (Installation) | Início: Escalonamento de privilégio suspeito |
| 10/12/2026 03:05:00 | F-14 | Alto | Exploração (Exploitation) | Início: Conflito IP x MAC em 10.10.30.15 (WS-FIN-005) (possível ARP spoofing) |
| 10/12/2026 03:06:00 | F-14 | Alto | Exploração (Exploitation) | Última evidência: Conflito IP x MAC em 10.10.30.15 (WS-FIN-005) (possível ARP spoofing) |
| 10/12/2026 03:13:00 | F-01 | Crítico | Ações no objetivo (Actions on Objectives) | Início: Possível exfiltração de dados: 2.29 GB para 203.0.113.66 |
| 10/12/2026 03:35:00 | F-01 | Crítico | Ações no objetivo (Actions on Objectives) | Última evidência: Possível exfiltração de dados: 2.29 GB para 203.0.113.66 |
| 10/12/2026 03:50:00 | F-06 | Crítico | Ações no objetivo (Actions on Objectives) | Início: Limpeza/desativação de trilha de auditoria |
| 10/12/2026 08:24:34 | F-09 | Alto | Exploração (Exploitation) | Última evidência: Viagem impossível na conta fernanda.lima |
| 10/12/2026 09:09:08 | F-10 | Alto | Exploração (Exploitation) | Início: Viagem impossível na conta roberto.nogueira |
| 10/12/2026 09:40:01 | F-07 | Alto | Entrega (Delivery) | Última evidência: Dispositivos não inventariados na rede (3) |
| 10/12/2026 09:40:01 | F-10 | Alto | Exploração (Exploitation) | Última evidência: Viagem impossível na conta roberto.nogueira |
| 10/12/2026 22:10:00 | F-13 | Alto | Exploração (Exploitation) | Última evidência: Acessos fora do horário comercial (3) |

## 8. Atividade por usuário

| Usuário | ID | Logins OK | Falhas | Fora do horário | IPs | MACs | Locais | Achados |
|---|---|---:|---:|---:|---|---|---|---:|
| fernanda.lima | u-1001 | 2 | 14 | 1 | 10.10.20.11, 203.0.113.66 | 02:1a:2b:14:00:0b, 02:77:aa:00:66:01 | Amsterdam (VPS/hosting)/NL, Curitiba (sede - rede interna)/BR | 6 |
| svc-backup | u-9001 | 1 | 0 | 1 | 10.10.200.14 | - | Curitiba (sede - rede interna)/BR | 3 |
| joao.pereira | u-1002 | 1 | 2 | 0 | 10.10.20.12, 203.0.113.66 | 02:1a:2b:14:00:0c, 02:77:aa:00:66:01 | Amsterdam (VPS/hosting)/NL, Curitiba (sede - rede interna)/BR | 2 |
| aline.rocha | u-1003 | 1 | 1 | 0 | 10.10.20.13, 203.0.113.66 | 02:1a:2b:14:00:0d, 02:77:aa:00:66:01 | Amsterdam (VPS/hosting)/NL, Curitiba (sede - rede interna)/BR | 2 |
| bruno.alves | u-1004 | 1 | 1 | 0 | 10.10.20.14, 203.0.113.66 | 02:1a:2b:14:00:0e, 02:77:aa:00:66:01 | Amsterdam (VPS/hosting)/NL, Curitiba (sede - rede interna)/BR | 2 |
| camila.ribeiro | u-1005 | 1 | 1 | 0 | 10.10.20.15, 203.0.113.66 | 02:1a:2b:14:00:0f, 02:77:aa:00:66:01 | Amsterdam (VPS/hosting)/NL, Curitiba (sede - rede interna)/BR | 2 |
| diego.martins | u-1006 | 1 | 1 | 0 | 10.10.20.16, 203.0.113.66 | 02:1a:2b:14:00:10, 02:77:aa:00:66:01 | Amsterdam (VPS/hosting)/NL, Curitiba (sede - rede interna)/BR | 2 |
| elisa.carvalho | u-1007 | 1 | 1 | 0 | 10.10.20.17, 203.0.113.66 | 02:1a:2b:14:00:11, 02:77:aa:00:66:01 | Amsterdam (VPS/hosting)/NL, Curitiba (sede - rede interna)/BR | 2 |
| marcos.vieira | u-1015 | 1 | 1 | 0 | 10.10.30.13, 203.0.113.66 | 02:1a:2b:1e:00:0d, 02:77:aa:00:66:01 | Amsterdam (VPS/hosting)/NL, Curitiba (sede - rede interna)/BR | 2 |
| natalia.moura | u-1016 | 1 | 1 | 0 | 10.10.30.14, 203.0.113.66 | 02:1a:2b:1e:00:0e, 02:77:aa:00:66:01 | Amsterdam (VPS/hosting)/NL, Curitiba (sede - rede interna)/BR | 2 |
| otavio.ramos | u-1017 | 1 | 1 | 0 | 10.10.30.15, 203.0.113.66 | 02:1a:2b:1e:00:0f, 02:77:aa:00:66:01 | Amsterdam (VPS/hosting)/NL, Curitiba (sede - rede interna)/BR | 2 |
| rafael.dias | u-1019 | 1 | 1 | 0 | 10.10.30.17, 203.0.113.66 | 02:1a:2b:1e:00:11, 02:77:aa:00:66:01 | Amsterdam (VPS/hosting)/NL, Curitiba (sede - rede interna)/BR | 2 |
| roberto.nogueira | u-1013 | 2 | 0 | 0 | 10.10.30.11, 192.0.2.44 | 02:1a:2b:1e:00:0b, 02:55:10:00:00:44 | Curitiba (sede - rede interna)/BR, Lisboa/PT | 2 |
| marina.souza | u-1021 | 2 | 0 | 1 | 10.10.40.11 | 02:1a:2b:28:00:0b | Curitiba (sede - rede interna)/BR | 1 |
| ana.beatriz | u-1023 | 1 | 0 | 0 | 10.10.40.13 | 02:1a:2b:28:00:0d | Curitiba (sede - rede interna)/BR | 0 |
| carlos.eduardo | u-1022 | 1 | 0 | 0 | 10.10.40.12 | 02:1a:2b:28:00:0c | Curitiba (sede - rede interna)/BR | 0 |
| felipe.araujo | u-1008 | 1 | 0 | 0 | 10.10.20.18 | 02:1a:2b:14:00:12 | Curitiba (sede - rede interna)/BR | 0 |
| gabriela.mendes | u-1009 | 1 | 0 | 0 | 10.10.20.19 | 02:1a:2b:14:00:13 | Curitiba (sede - rede interna)/BR | 0 |
| henrique.barros | u-1010 | 1 | 0 | 0 | 10.10.20.20 | 02:1a:2b:14:00:14 | Curitiba (sede - rede interna)/BR | 0 |
| isabela.freitas | u-1011 | 1 | 0 | 0 | 10.10.20.21 | 02:1a:2b:14:00:15 | Curitiba (sede - rede interna)/BR | 0 |
| juliana.castro | u-1014 | 1 | 0 | 0 | 198.51.100.24 | - | Sao Paulo/BR | 0 |
| lucas.teixeira | u-1012 | 1 | 0 | 0 | 10.10.20.22 | 02:1a:2b:14:00:16 | Curitiba (sede - rede interna)/BR | 0 |
| patricia.gomes | u-1024 | 1 | 0 | 0 | 10.10.40.14 | 02:1a:2b:28:00:0e | Curitiba (sede - rede interna)/BR | 0 |
| paula.correia | u-1018 | 1 | 0 | 0 | 198.51.100.23 | - | Sao Paulo/BR | 0 |
| sabrina.lopes | u-1020 | 1 | 0 | 0 | 10.10.30.18 | 02:1a:2b:1e:00:12 | Curitiba (sede - rede interna)/BR | 0 |

## 9. Visão de rede

- Conexões permitidas: 118 | bloqueadas: 44
- Protocolos: TCP (285)
- Portas de destino mais acessadas: 443 (216), 445 (24), 3389 (18), 1433 (7), 8080 (5), 23 (4), 22 (2), 110 (1), 143 (1), 21 (1)
- Origens mais bloqueadas: 203.0.113.66 (15), 10.10.200.14 (2), 10.10.30.15 (1), 10.10.99.23 (1), 192.0.2.100 (1), 192.0.2.101 (1), 192.0.2.102 (1), 192.0.2.103 (1), 192.0.2.104 (1), 192.0.2.105 (1)
- VLANs observadas: VLAN 20 (113), VLAN 30 (79), VLAN 40 (41), VLAN 200 (14), VLAN 10 (12), VLAN 99 (6)

## 10. Cobertura de controles ISO/IEC 27001:2022

| Controle | Achados |
|---|---|
| A.8.16 Atividades de monitoramento | F-03, F-04, F-06, F-09, F-10, F-11, F-13 |
| A.8.20 Segurança de redes | F-02, F-04, F-07, F-08, F-11, F-12, F-14 |
| A.5.17 Informações de autenticação | F-03, F-09, F-10, F-12 |
| A.8.22 Segregação de redes | F-02, F-04, F-08, F-14 |
| A.8.5 Autenticação segura | F-03, F-09, F-10, F-12 |
| A.8.15 Registro de logs | F-06, F-15 |
| A.8.2 Direitos de acesso privilegiado | F-05, F-13 |
| A.8.21 Segurança dos serviços de rede | F-02, F-08 |
| A.5.14 Transferência de informações | F-01 |
| A.5.15 Controle de acesso | F-13 |
| A.5.18 Direitos de acesso | F-05 |
| A.5.24 Planejamento da gestão de incidentes | F-01 |
| A.5.28 Coleta de evidências | F-06 |
| A.5.9 Inventário de ativos | F-14 |
| A.5.9 Inventário de informações e outros ativos associados | F-07 |
| A.8.1 Dispositivos endpoint do usuário | F-07 |
| A.8.12 Prevenção de vazamento de dados | F-01 |
| A.8.17 Sincronização do relógio | F-15 |
| A.8.32 Gestão de mudancas | F-05 |
| A.8.8 Gestão de vulnerabilidades técnicas | F-11 |

---
Evidências completas: exportações `records.csv` (planilha) e `records.ndjson` (ECS, para SIEM).
