# Registro de Riscos Cibernéticos e Cenários de Incidente

> Organização fictícia: uma cooperativa financeira de porte médio, com sede, agências,
> data center próprio e acesso remoto por VPN. Todos os valores são ilustrativos.

## Escalas

**Probabilidade (P)**

| Nota | Rótulo | Critério |
|:-:|---|---|
| 1 | Rara | Sem ocorrência conhecida; exige condições excepcionais |
| 2 | Improvável | Pode ocorrer em alguns anos |
| 3 | Possível | Já ocorreu no setor; pode ocorrer no ano |
| 4 | Provável | Indícios recorrentes nos logs; esperado no ano |
| 5 | Quase certa | Observado nos logs do período auditado |

**Impacto (I)**

| Nota | Rótulo | Financeiro | Dados pessoais / regulatório | Operação |
|:-:|---|---|---|---|
| 1 | Insignificante | Desprezível | Nenhum dado afetado | Sem interrupção |
| 2 | Menor | Baixo | Dados internos não pessoais | Degradação < 1 h |
| 3 | Moderado | Relevante | Dados pessoais de poucos titulares | Interrupção parcial < 4 h |
| 4 | Maior | Alto | Dados pessoais em volume; comunicação à ANPD provável | Serviço crítico fora < 24 h |
| 5 | Severo | Muito alto | Dados financeiros/sensíveis em massa; incidente relevante ao regulador | Serviço crítico fora > 24 h |

**Nível = P × I** (mesma régua do código, `RiskLevel.fromMatrixScore`):

| Score | Nível | Prazo de tratamento |
|:-:|---|---|
| 20–25 | Crítico | 24 horas |
| 12–19 | Alto | 7 dias |
| 6–11 | Médio | 30 dias |
| 1–5 | Baixo | 90 dias |

**Apetite de risco (ilustrativo):** nenhum risco residual acima de *Médio* é aceito
sem aprovação formal do comitê de riscos.

## Registro

| ID | Risco | Causa / vulnerabilidade | Ativos | P | I | Inerente | Tratamento | Controles (ISO 27002:2022) | KRI | Residual alvo |
|---|---|---|---|:-:|:-:|:-:|---|---|---|:-:|
| R-01 | Comprometimento de credenciais de colaboradores | Senhas fracas, VPN sem MFA, ausência de bloqueio progressivo | VPN, AD, e-mail | 4 | 4 | **16 Alto** | Mitigar: MFA resistente a phishing, bloqueio progressivo, detecção de spraying | 5.17, 8.5 | KRI-01, KRI-02, KRI-03 | 6 |
| R-02 | Exposição de serviço administrativo à internet | RDP/SSH publicados sem gateway; regra de firewall temporária esquecida | DMZ, jump server | 4 | 5 | **20 Crítico** | Mitigar: remover NAT, acesso só via VPN + bastion com MFA, revisão trimestral de regras | 8.20, 8.21 | KRI-04 | 5 |
| R-03 | Vazamento de dados financeiros/pessoais | Ausência de DLP e de alerta de volume de saída; servidor de arquivos com acesso amplo | FS-FIN-01, DB-CORE-01 | 3 | 5 | **15 Alto** | Mitigar: DLP, egress filtering, baseline de volume, least privilege em compartilhamentos | 5.14, 8.12 | KRI-07 | 5 |
| R-04 | Movimentação lateral após intrusão | Rede plana entre VPN e servidores; SMB liberado entre segmentos | VLAN 10/200 | 3 | 5 | **15 Alto** | Mitigar: microsegmentação, ACL entre VLANs, EDR | 8.22, 8.16 | KRI-10 | 6 |
| R-05 | Dispositivo não autorizado na rede | Portas de switch sem 802.1X; CMDB desatualizada | LAN das agências | 4 | 3 | **12 Alto** | Mitigar: NAC/802.1X, conciliação DHCP × CMDB automática | 5.9, 8.1 | KRI-05 | 4 |
| R-06 | Falha de segregação de rede | VLAN de visitantes/quarentena roteando para a rede interna | VLAN 99 | 3 | 4 | **12 Alto** | Mitigar: deny-by-default entre VLANs, testes periódicos de segmentação | 8.22 | — | 3 |
| R-07 | Abuso de privilégio / mudança não autorizada | Concessão de privilégio sem change; contas de serviço interativas | AD, contas `svc-*` | 3 | 4 | **12 Alto** | Mitigar: PAM, aprovação dupla, revisão mensal de grupos privilegiados | 5.18, 8.2, 8.32 | KRI-06 | 4 |
| R-08 | Perda ou adulteração de trilhas de auditoria | Logs locais apagáveis; sem envio imutável ao SIEM; relógios dessincronizados | Servidores, firewall | 3 | 4 | **12 Alto** | Mitigar: envio em tempo real a armazenamento WORM, NTP, alerta de limpeza | 8.15, 8.17 | KRI-09 | 4 |
| R-09 | Interceptação na LAN (ARP spoofing / AiTM) | Ausência de Dynamic ARP Inspection e DHCP snooping | LAN financeira | 2 | 4 | **8 Médio** | Mitigar: DAI, DHCP snooping, port security | 8.20 | — | 2 |
| R-10 | Indisponibilidade por ransomware | Backups acessíveis pela rede de produção; restauração não testada | Servidores críticos | 3 | 5 | **15 Alto** | Mitigar: backup imutável/offline, teste de restauração trimestral | 8.13, 5.30 | — | 6 |
| R-11 | Risco de terceiros e nuvem | Fornecedores com acesso remoto e sem avaliação de segurança | Integrações | 3 | 4 | **12 Alto** | Mitigar/transferir: due diligence, cláusulas contratuais, acesso temporário | 5.19–5.23 | — | 6 |
| R-12 | Engenharia social / phishing | Baixa maturidade de conscientização | Todos | 4 | 3 | **12 Alto** | Mitigar: campanhas periódicas, simulações, reporte fácil | 6.3, 8.23 | — | 6 |

> Os riscos R-01 a R-09 têm **detecção automatizada** no módulo `logaudit`; o
> relatório de cada auditoria reavalia a probabilidade com base no que foi observado nos
> logs (um risco "possível" passa a "quase certo" quando o detector dispara).

## Cenários de incidente

Cada cenário é um encadeamento plausível de eventos usado em análise de impacto,
exercícios de mesa (*tabletop*) e validação dos detectores.

### C-01 — Credential stuffing na VPN seguido de exfiltração
- **Gatilho:** lista de senhas vazadas testada contra a VPN SSL.
- **Sequência:** spraying (LA-002) → força bruta em uma conta (LA-001) → login
  bem-sucedido → movimentação lateral SMB (LA-012) → envio de grande volume a IP
  externo (LA-013).
- **Impacto:** vazamento de dados de cooperados; comunicação à ANPD e aos titulares;
  possível incidente relevante a reportar ao regulador.
- **Detecção esperada:** KRI-02 e KRI-03 vermelhos em minutos; KRI-07 vermelho na
  exfiltração.
- **Resposta:** bloquear IP de origem, resetar credenciais, isolar host, preservar
  evidências (A.5.28), acionar plano de resposta e comunicação.

### C-02 — Serviço RDP esquecido exposto
- **Gatilho:** regra de NAT temporária criada para um fornecedor e nunca removida.
- **Sequência:** varredura externa (LA-003) → conexão aceita em 3389 (LA-004) →
  tentativa de acesso.
- **Impacto:** porta de entrada para ransomware.
- **Detecção esperada:** KRI-04 > 0 (vermelho imediato).

### C-03 — Insider com privilégio indevido
- **Gatilho:** conta de serviço recebe privilégio de administrador sem mudança aprovada.
- **Sequência:** concessão de privilégio (LA-007) → acessos fora do horário (LA-006) →
  limpeza de logs (LA-008).
- **Impacto:** fraude e perda de rastreabilidade.

### C-04 — Dispositivo intruso na agência
- **Gatilho:** notebook pessoal ligado em ponto de rede da agência.
- **Sequência:** DHCP concede IP na VLAN de quarentena (LA-010) → tráfego da VLAN 99
  alcança servidores (LA-011) → conflito IP × MAC com estação do financeiro (LA-009).
- **Impacto:** interceptação de tráfego e acesso a sistemas internos.

### C-05 — Viagem impossível
- **Gatilho:** credencial usada em dois países com intervalo incompatível.
- **Sequência:** login em Curitiba → login em Lisboa 40 minutos depois (LA-005).
- **Impacto:** sessão sequestrada ou credencial compartilhada.

## Processo de atualização

1. A cada auditoria automatizada, os achados são confrontados com este registro.
2. Achado sem risco correspondente → novo risco é proposto.
3. Riscos cujo KRI fica vermelho por dois ciclos seguidos sobem de probabilidade.
4. Revisão formal trimestral pelo comitê de riscos, com aceite registrado.
