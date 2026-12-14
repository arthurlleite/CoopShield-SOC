# Anatomia de um Ataque: o Cenário de Exemplo Passo a Passo

O conjunto de logs sintéticos em [`samples/log-audit/logs`](../../samples/log-audit/logs/)
conta uma intrusão completa em uma cooperativa fictícia na madrugada de 10/12/2026. Este
documento reconstrói o ataque **só com o que os logs mostram**, do jeito que um
analista faria, e mostra o que cada fase revela sobre o risco.

> Todos os IPs externos são de faixas reservadas para documentação (RFC 5737), os
> internos são RFC 1918 e os MACs usam o bit "localmente administrado" (`02:`).
> Nenhum dado é real.

## Visão geral

```mermaid
timeline
    title Linha do tempo do incidente (10/12/2026, horário de Brasília)
    01:52 : Notebook desconhecido recebe IP na VLAN 99
    01:58 : VLAN 99 alcança servidores internos
    02:10 : Varredura de portas a partir de 203.0.113.66
    02:11 : RDP do jump server aceito a partir da internet
    02:20 : Password spraying na VPN
    02:27 : Força bruta em fernanda.lima → sucesso 02:31
    02:38 : Movimentação lateral via SMB a partir do pool VPN
    02:55 : svc-backup concede privilégio administrativo a fernanda.lima
    03:05 : Conflito IP × MAC em WS-FIN-005 (ARP spoofing)
    03:13 : 2,29 GB saem de FS-FIN-01 para 203.0.113.66
    03:50 : Log de segurança limpo
```

## Fase a fase (Cyber Kill Chain × MITRE ATT&CK)

### 1. Reconhecimento — *Reconnaissance*
| | |
|---|---|
| **O que os logs mostram** | `firewall.log`: dezenas de `SYN` de `203.0.113.66` para portas diferentes em poucos minutos, a maioria com `[FW-DROP]` |
| **Técnica** | T1595.001 Active Scanning · T1046 Network Service Discovery |
| **Achado** | F-11 (LA-003) |
| **Leitura de risco** | O atacante está mapeando o perímetro. É um indicador **antecedente**, e o KRI-08 (tráfego bloqueado) sobe para âmbar |

### 2. Entrega — *Delivery*
| | |
|---|---|
| **O que os logs mostram** | Conexão `ACCEPT` da internet para `172.16.50.20:3389` (JUMP-RDP-01, DMZ). Em paralelo, `dhcp.log` mostra `DHCPACK` para o MAC `02:99:00:00:0b:ad` (hostname `DESKTOP-7Q2K9LM`) na VLAN 99, ausente da CMDB, que em seguida alcança a VLAN de servidores |
| **Técnica** | T1133 External Remote Services · T1200 Hardware Additions · T1599 Network Boundary Bridging |
| **Achados** | F-08 (LA-004), F-07 (LA-010), F-02 (LA-011) |
| **Leitura de risco** | Duas portas de entrada: uma exposição de perímetro e uma falha de segmentação interna. KRI-04 e KRI-05 vão para vermelho |

### 3. Exploração — *Exploitation*
| | |
|---|---|
| **O que os logs mostram** | `auth.jsonl`: o mesmo IP tenta 1–2 senhas em mais de 10 contas (spraying) e depois concentra tentativas em `fernanda.lima` até um `event.outcome: success` às 02:31 a partir de Amsterdam. Às 08:24 a mesma conta autentica na sede em Curitiba: 10.118 km em 352 min, o que exigiria 1.720 km/h. Outra conta (`roberto.nogueira`) mostra o mesmo padrão a partir de Lisboa |
| **Técnica** | T1110.003 Password Spraying · T1110.001 Password Guessing · T1078 Valid Accounts |
| **Achados** | F-12 (LA-002), F-03 (LA-001), F-09/F-10 (LA-005), F-13 (LA-006) |
| **Leitura de risco** | O risco deixa de ser potencial: há **credencial válida comprometida**. KRI-01 chega a 47 % e KRI-03 fica em 2 contas |

### 4. Instalação / persistência — *Installation*
| | |
|---|---|
| **O que os logs mostram** | A conta de serviço `svc-backup`, a partir do pool da VPN (`10.10.200.14`), concede privilégio administrativo à conta comprometida `fernanda.lima`, fora de qualquer janela de mudança |
| **Técnica** | T1098 Account Manipulation |
| **Achado** | F-05 (LA-007) |
| **Leitura de risco** | Persistência por meio de conta de serviço e de privilégio extra: resetar só a senha do usuário não basta; é preciso revisar grupos privilegiados e a conta de serviço |

### 5. Movimentação lateral e interceptação
| | |
|---|---|
| **O que os logs mostram** | `netflow.jsonl`: `10.10.200.14` (pool da VPN) abre conexões TCP/445 para vários servidores em poucos minutos. No `dhcp.log`/firewall, o IP `10.10.30.15` (WS-FIN-005) aparece com um MAC diferente do inventariado |
| **Técnica** | T1021.002 SMB/Windows Admin Shares · T1557.002 ARP Cache Poisoning |
| **Achados** | F-04 (LA-012), F-14 (LA-009) |
| **Leitura de risco** | Rede plana entre VPN e servidores: a segmentação (A.8.22) não está contendo o atacante |

### 6. Ações no objetivo — *Actions on Objectives*
| | |
|---|---|
| **O que os logs mostram** | Fluxos de `10.10.10.20` (FS-FIN-01, servidor de arquivos do financeiro) para `203.0.113.66` somando **2,29 GB**, e depois um evento de **limpeza do log de segurança** no controlador de domínio, de novo pela conta `svc-backup` |
| **Técnica** | T1048 Exfiltration Over Alternative Protocol · T1070.001 Clear Windows Event Logs |
| **Achados** | F-01 (LA-013), F-06 (LA-008) |
| **Leitura de risco** | Impacto materializado: possível vazamento de dados financeiros e pessoais, com tentativa de apagar rastros. Aciona LGPD (art. 48) e avaliação de incidente relevante |

### Transversal — qualidade da coleta
Duas linhas truncadas foram encontradas (F-15, LA-014, T1562.006). Elas não foram
descartadas: entram no KRI-09 e no relatório, porque **falha de coleta também é
risco**. Um atacante que consegue cegar o monitoramento reduz a probabilidade de ser
detectado.

## O que a análise correlacionada revela

Isolado, cada evento poderia passar como ruído: uma varredura, um login noturno, um
backup grande. Correlacionados por **IP, usuário, MAC, VLAN, geolocalização e
horário**, os eventos mostram que:

- o **mesmo IP externo** (`203.0.113.66`) varre, faz spraying e recebe a exfiltração;
- a **conta comprometida** é usada a partir do pool da VPN que inicia a movimentação
  lateral;
- a **sequência temporal** percorre 6 fases da Kill Chain em menos de 2 horas.

Por isso o relatório recomenda tratar o conjunto como **um único incidente de
segurança** e prioriza o plano de ação pelo nível de risco: bloqueio do IP, reset de
credenciais e revogação do privilégio em até 24 h; segmentação e MFA em até 7 dias.

## Controles que teriam quebrado a cadeia

| Fase | Controle preventivo | Controle detectivo (já no projeto) |
|---|---|---|
| Reconhecimento | Reduzir superfície exposta | LA-003 |
| Entrega | Nenhum serviço admin publicado; NAC/802.1X; deny-by-default entre VLANs | LA-004, LA-010, LA-011 |
| Exploração | MFA, bloqueio progressivo, acesso condicional por geolocalização | LA-001, LA-002, LA-005 |
| Instalação | PAM, aprovação dupla de privilégio | LA-007 |
| Movimentação | Microsegmentação, SMB restrito, DAI/DHCP snooping | LA-012, LA-009 |
| Objetivo | DLP, egress filtering, logs imutáveis no SIEM | LA-013, LA-008 |
