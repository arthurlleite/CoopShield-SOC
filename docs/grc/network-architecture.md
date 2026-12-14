# Arquitetura de Rede de Referência

Rede **fictícia** usada nos dados sintéticos e nos detectores. Serve para mostrar como
os conceitos de rede (TCP/IP, LAN, WAN, VLAN, DMZ, VPN e links) se traduzem em
controles de segurança e em logs auditáveis.

## Topologia

```mermaid
flowchart TB
    INET((Internet)):::ext
    ISP1[Link 1 — operadora A<br/>fibra dedicada]:::wan
    ISP2[Link 2 — operadora B<br/>redundância]:::wan
    FW[fw-edge-01<br/>firewall de borda / NAT<br/>netfilter]:::sec
    subgraph DMZ[VLAN 50 — DMZ 172.16.50.0/24]
        VPN[VPN-GW-01<br/>VPN SSL :443]
        WEB[WEB-01<br/>canais digitais :443]
        JUMP[JUMP-RDP-01<br/>bastion RDP :3389]
    end
    CORE[Core switch L3<br/>roteamento inter-VLAN + ACL]:::sec
    subgraph LAN[Rede interna 10.10.0.0/16]
        V10[VLAN 10 — Servidores<br/>10.10.10.0/24<br/>DC, arquivos, core, banco, backup]
        V20[VLAN 20 — Atendimento<br/>10.10.20.0/24]
        V30[VLAN 30 — Financeiro<br/>10.10.30.0/24]
        V40[VLAN 40 — TI<br/>10.10.40.0/24]
        V99[VLAN 99 — Quarentena / visitantes<br/>10.10.99.0/24<br/>não confiável]:::bad
        V200[Pool VPN<br/>10.10.200.0/24]
    end
    WANAG[WAN para agências<br/>SD-WAN / MPLS]:::wan
    AG[Agências]
    DHCP[dhcp-01]
    SIEM[(Coleta de logs<br/>SIEM / CoopShield)]:::sec

    INET --- ISP1 & ISP2 --> FW
    FW --> DMZ
    FW --> CORE
    CORE --> V10 & V20 & V30 & V40 & V99 & V200
    CORE --- WANAG --- AG
    DHCP -. DHCPACK .-> V20 & V30 & V40 & V99
    FW -. syslog .-> SIEM
    DHCP -. syslog .-> SIEM
    VPN -. ECS JSON .-> SIEM
    CORE -. NetFlow/IPFIX .-> SIEM

    classDef ext fill:#1f2937,color:#fff
    classDef wan fill:#0e7490,color:#fff
    classDef sec fill:#065f46,color:#fff
    classDef bad fill:#7f1d1d,color:#fff
```

## Segmentos

| VLAN | Sub-rede | Função | Confiança | Pode falar com |
|:-:|---|---|---|---|
| 10 | 10.10.10.0/24 | Servidores (DC, arquivos, core, banco, backup) | Alta | Respostas às VLANs internas; saída só para atualizações autorizadas |
| 20 | 10.10.20.0/24 | Estações de atendimento | Média | Aplicações em VLAN 10 (443), DC (Kerberos/LDAP/DNS) |
| 30 | 10.10.30.0/24 | Estações do financeiro | Média | Servidor de arquivos financeiro, core |
| 40 | 10.10.40.0/24 | Estações de TI | Média-alta | Gerência via bastion |
| 50 | 172.16.50.0/24 | DMZ | Exposta | Internet entra só em 443; DMZ → interna somente portas específicas |
| 99 | 10.10.99.0/24 | Quarentena / visitantes | **Não confiável** | Somente internet; **nunca** a rede interna |
| — | 10.10.200.0/24 | Pool de clientes VPN | Condicional | Aplicações autorizadas; **sem** SMB/RDP direto para servidores |

## Matriz de fluxos (política deny-by-default)

| Origem → Destino | Protocolo/porta | Decisão | Detector se violado |
|---|---|:-:|---|
| Internet → DMZ VPN/WEB | TCP 443 | Permitir | — |
| Internet → qualquer | TCP 22, 23, 135, 445, 3389, 5985, 5986 | **Negar** | LA-004 |
| Internet → qualquer (muitas portas) | TCP SYN | Negar | LA-003 |
| VLAN 99 → 10.10.0.0/16 | qualquer | **Negar** | LA-011 |
| Pool VPN → VLAN 10 | TCP 445 em vários hosts | Negar | LA-012 |
| Interna → Internet | volume acima do baseline | Alertar | LA-013 |
| Qualquer → VLAN 10 | TCP 3389 / 5985 | Somente a partir do bastion | LA-012 |

## Pilha TCP/IP e onde cada evidência nasce

| Camada | Exemplo no projeto | Campo auditado |
|---|---|---|
| Enlace (L2) | Quadro Ethernet; VLAN 802.1Q; ARP | **MAC de origem** (extraído do campo `MAC=` do netfilter), **VLAN** (`eth1.N`) |
| Rede (L3) | IPv4, roteamento inter-VLAN, NAT | `SRC`, `DST`, `TTL`, ID; classificação privado/público/documentação |
| Transporte (L4) | TCP (SYN, portas), UDP (DHCP 67/68) | `PROTO`, `SPT`, `DPT`, flags |
| Aplicação (L7) | VPN SSL, Kerberos/LDAP, SMB, RDP, DHCP | usuário, ID, resultado, sessão, hostname, bytes |

Exemplo de linha de firewall e como ela é decomposta:

```
2026-12-10T00:56:00.000-03:00 fw-edge-01 kernel: [FW-DROP] IN=eth0 OUT=eth1.50
  MAC=02:1a:2b:01:00:01:02:00:5e:00:00:01:08:00 SRC=192.0.2.113 DST=172.16.50.10
  PROTO=TCP SPT=44302 DPT=3389 SYN
```

| Campo | Valor | Significado |
|---|---|---|
| `@timestamp` | 2026-12-10 00:56:00 −03:00 | Data, hora e fuso (exigido; logs sem fuso viram achado LA-014) |
| `event.action` | `FW-DROP` | Conexão negada |
| `MAC=` bytes 1–6 / 7–12 / 13–14 | destino / **origem `02:00:5e:00:00:01`** / EtherType 0x0800 (IPv4) | MAC do último salto L2 |
| `OUT=eth1.50` | VLAN 50 | Segmento de destino (DMZ) |
| `SRC` / `DST` | 192.0.2.113 → 172.16.50.10 | Origem externa (geolocalizada) → WEB-01 |
| `DPT=3389` + `SYN` | RDP, início de conexão TCP | Tentativa em porta administrativa |

> **Por que o MAC de origem nem sempre identifica o dispositivo:** depois de um
> roteador, o MAC de origem do quadro é o do próprio roteador. O detector de
> dispositivos desconhecidos (LA-010) ignora MACs que só aparecem em tráfego roteado e
> usa o DHCP como fonte da verdade sobre "quem está na LAN". Isso evita falso positivo.

## WAN e links

- **Dois links de internet** de operadoras diferentes (redundância). A perda de um link
  é risco de disponibilidade e não aparece em log de segurança; entra no registro de
  riscos como risco operacional.
- **Agências via SD-WAN/MPLS**, com o mesmo plano de VLANs replicado. A segmentação
  precisa ser igual em todas as pontas: uma agência com VLAN de visitantes roteando
  para dentro anula a política inteira.
- **VPN SSL** para colaboradores remotos e fornecedores, com MFA e perfil por grupo. O
  pool da VPN é tratado como zona de confiança condicional, não como LAN.
