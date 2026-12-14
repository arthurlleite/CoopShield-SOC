export const REPO_URL = 'https://github.com/arthurlleite/CoopShield-SOC';
export const blob = (path: string) => `${REPO_URL}/blob/main/${path}`;
export const tree = (path: string) => `${REPO_URL}/tree/main/${path}`;

export interface Detector {
  id: string;
  name: string;
  mitre: string;
  iso: string;
  signal: string;
}

export const DETECTORS: Detector[] = [
  { id: 'LA-001', name: 'Força bruta', mitre: 'T1110.001', iso: 'A.8.5', signal: '≥ 5 falhas na mesma conta em 10 min (e sucesso em seguida)' },
  { id: 'LA-002', name: 'Password spraying', mitre: 'T1110.003', iso: 'A.5.17', signal: 'Mesmo IP testando ≥ 5 contas em 30 min' },
  { id: 'LA-003', name: 'Varredura de portas', mitre: 'T1046', iso: 'A.8.8', signal: '≥ 10 portas distintas do mesmo IP em 5 min' },
  { id: 'LA-004', name: 'Serviço administrativo exposto', mitre: 'T1133', iso: 'A.8.20', signal: 'RDP/SSH/SMB/WinRM aceito a partir da internet' },
  { id: 'LA-005', name: 'Viagem impossível', mitre: 'T1078', iso: 'A.8.5', signal: 'Logins que exigiriam > 900 km/h entre si' },
  { id: 'LA-006', name: 'Acesso fora do horário', mitre: 'T1078', iso: 'A.8.16', signal: 'Login bem-sucedido fora de 07h–20h ou no fim de semana' },
  { id: 'LA-007', name: 'Mudança de privilégio', mitre: 'T1098', iso: 'A.8.2', signal: 'Concessão de privilégio fora de mudança aprovada' },
  { id: 'LA-008', name: 'Adulteração de logs', mitre: 'T1070.001', iso: 'A.8.15', signal: 'Trilha de auditoria limpa ou desativada' },
  { id: 'LA-009', name: 'Conflito IP × MAC', mitre: 'T1557.002', iso: 'A.8.20', signal: 'Mesmo IP com MACs diferentes (ARP spoofing)' },
  { id: 'LA-010', name: 'Dispositivo desconhecido', mitre: 'T1200', iso: 'A.5.9', signal: 'MAC com IP via DHCP fora da CMDB' },
  { id: 'LA-011', name: 'Falha de segregação', mitre: 'T1599', iso: 'A.8.22', signal: 'VLAN não confiável alcançando a rede interna' },
  { id: 'LA-012', name: 'Movimentação lateral', mitre: 'T1021.002', iso: 'A.8.22', signal: 'Um host abrindo SMB/RDP para ≥ 5 hosts em 30 min' },
  { id: 'LA-013', name: 'Exfiltração de dados', mitre: 'T1048', iso: 'A.8.12', signal: '≥ 500 MB de saída para destino externo' },
  { id: 'LA-014', name: 'Qualidade da coleta', mitre: 'T1562.006', iso: 'A.8.15', signal: 'Linhas ilegíveis, truncadas ou sem fuso horário' },
];

export interface KillChainPhase {
  key: string;
  name: string;
  english: string;
  what: string;
  evidence: string;
  findings: string[];
  techniques: string[];
  control: string;
}

export const KILL_CHAIN: KillChainPhase[] = [
  {
    key: 'recon',
    name: 'Reconhecimento',
    english: 'Reconnaissance',
    what: 'O atacante mapeia o perímetro em busca de serviços abertos.',
    evidence: 'firewall.log: dezenas de SYN de 203.0.113.66 para portas diferentes, quase todos com FW-DROP.',
    findings: ['F-11'],
    techniques: ['T1595.001', 'T1046'],
    control: 'Reduzir a superfície exposta; alertar varreduras (LA-003).',
  },
  {
    key: 'delivery',
    name: 'Entrega',
    english: 'Delivery',
    what: 'Duas portas de entrada: RDP do jump server aceito da internet e um notebook desconhecido na VLAN de quarentena.',
    evidence: 'ACCEPT para 172.16.50.20:3389; DHCPACK para 02:99:00:00:0b:ad na VLAN 99, fora da CMDB, alcançando servidores.',
    findings: ['F-08', 'F-07', 'F-02'],
    techniques: ['T1133', 'T1200', 'T1599'],
    control: 'Nenhum serviço admin publicado; NAC/802.1X; deny-by-default entre VLANs.',
  },
  {
    key: 'exploit',
    name: 'Exploração',
    english: 'Exploitation',
    what: 'Spraying na VPN, força bruta em uma conta até o sucesso e uso da credencial a partir de outro país.',
    evidence: 'auth.jsonl: 11 contas atacadas; fernanda.lima com 14 falhas e sucesso às 02:31 a partir de Amsterdam; login na sede às 08:24 (1.720 km/h).',
    findings: ['F-12', 'F-03', 'F-09', 'F-10', 'F-13'],
    techniques: ['T1110.003', 'T1110.001', 'T1078'],
    control: 'MFA resistente a phishing, bloqueio progressivo, acesso condicional por geolocalização.',
  },
  {
    key: 'install',
    name: 'Instalação',
    english: 'Installation',
    what: 'Persistência: a conta de serviço svc-backup concede privilégio administrativo à conta comprometida.',
    evidence: 'Evento privilege-grant em dc-01 a partir do pool VPN 10.10.200.14, sem mudança aprovada.',
    findings: ['F-05'],
    techniques: ['T1098'],
    control: 'PAM, aprovação dupla e revisão mensal de grupos privilegiados.',
  },
  {
    key: 'lateral',
    name: 'Movimentação',
    english: 'Lateral movement',
    what: 'A partir do pool da VPN, conexões SMB para vários servidores e envenenamento ARP numa estação do financeiro.',
    evidence: 'netflow.jsonl: 10.10.200.14 → TCP/445 em vários hosts; 10.10.30.15 com dois MACs diferentes.',
    findings: ['F-04', 'F-14'],
    techniques: ['T1021.002', 'T1557.002'],
    control: 'Microsegmentação, SMB restrito, Dynamic ARP Inspection e DHCP snooping.',
  },
  {
    key: 'actions',
    name: 'Ações no objetivo',
    english: 'Actions on objectives',
    what: 'Exfiltração do servidor de arquivos do financeiro e limpeza da trilha de auditoria.',
    evidence: '2,29 GB de FS-FIN-01 para 203.0.113.66 em 12 fluxos; log Security limpo às 03:50.',
    findings: ['F-01', 'F-06'],
    techniques: ['T1048', 'T1070.001'],
    control: 'DLP, egress filtering, logs imutáveis enviados ao SIEM em tempo real.',
  },
];

export interface RiskEntry {
  id: string;
  risk: string;
  likelihood: number;
  impact: number;
  treatment: string;
  kri: string;
}

export const RISK_REGISTER: RiskEntry[] = [
  { id: 'R-01', risk: 'Comprometimento de credenciais de colaboradores', likelihood: 4, impact: 4, treatment: 'MFA, bloqueio progressivo, detecção de spraying', kri: 'KRI-01/02/03' },
  { id: 'R-02', risk: 'Serviço administrativo exposto à internet', likelihood: 4, impact: 5, treatment: 'Acesso só via VPN + bastion com MFA', kri: 'KRI-04' },
  { id: 'R-03', risk: 'Vazamento de dados financeiros e pessoais', likelihood: 3, impact: 5, treatment: 'DLP, egress filtering, baseline de volume', kri: 'KRI-07' },
  { id: 'R-04', risk: 'Movimentação lateral após intrusão', likelihood: 3, impact: 5, treatment: 'Microsegmentação e ACL entre VLANs', kri: 'KRI-10' },
  { id: 'R-05', risk: 'Dispositivo não autorizado na rede', likelihood: 4, impact: 3, treatment: 'NAC/802.1X e conciliação DHCP × CMDB', kri: 'KRI-05' },
  { id: 'R-06', risk: 'Falha de segregação de rede', likelihood: 3, impact: 4, treatment: 'Deny-by-default e testes de segmentação', kri: '—' },
  { id: 'R-07', risk: 'Abuso de privilégio / mudança não autorizada', likelihood: 3, impact: 4, treatment: 'PAM e aprovação dupla', kri: 'KRI-06' },
  { id: 'R-08', risk: 'Perda ou adulteração de trilhas de auditoria', likelihood: 3, impact: 4, treatment: 'Envio imutável ao SIEM, NTP', kri: 'KRI-09' },
  { id: 'R-09', risk: 'Interceptação na LAN (ARP spoofing)', likelihood: 2, impact: 4, treatment: 'DAI, DHCP snooping, port security', kri: '—' },
  { id: 'R-10', risk: 'Indisponibilidade por ransomware', likelihood: 3, impact: 5, treatment: 'Backup imutável e teste de restauração', kri: '—' },
];

export const FRAMEWORKS = [
  { name: 'ISO/IEC 27001:2022', detail: 'SGSI: avaliação e tratamento de riscos, monitoramento (9.1), auditoria interna (9.2)' },
  { name: 'ISO/IEC 27002:2022', detail: '22 controles do Anexo A monitorados ou evidenciados automaticamente' },
  { name: 'ISO/IEC 27032', detail: 'Cibersegurança: perímetro, identidade online, vazamento e incidentes' },
  { name: 'ISO/IEC 27005', detail: 'Matriz probabilidade × impacto 5×5 e critérios de aceitação' },
  { name: 'NIST CSF 2.0', detail: 'Subcategorias (DE.CM, PR.AA, ID.AM…) em cada achado' },
  { name: 'MITRE ATT&CK', detail: 'Técnica e tática associadas a cada detector' },
  { name: 'Cyber Kill Chain', detail: 'Fase de cada achado e cobertura da cadeia de ataque' },
  { name: 'CMN 4.893/2021 · LGPD', detail: 'Rastreabilidade, plano de resposta, comunicação de incidentes' },
];

export const TECH_STACK = [
  { group: 'Backend', items: ['Java 21', 'Spring Boot 3.5', 'Spring Security + JWT', 'Arquitetura hexagonal', 'Monólito modular'] },
  { group: 'Dados & eventos', items: ['Apache Kafka', 'MongoDB', 'Elastic Common Schema', 'NDJSON para SIEM'] },
  { group: 'Segurança', items: ['MITRE ATT&CK', 'RBAC', 'Tokenização', 'CSP', 'Neutralização de CSV injection'] },
  { group: 'Qualidade', items: ['JUnit 5', 'Testcontainers', 'GitHub Actions', 'Análise determinística'] },
  { group: 'Frontend', items: ['React 19', 'TypeScript 6', 'Vite 8', 'Three.js', 'React Three Fiber'] },
  { group: 'Rede', items: ['TCP/IP', 'VLAN 802.1Q', 'DHCP', 'netfilter/iptables', 'NetFlow'] },
];

export const PHASES: Array<{ name: string; status: 'done' | 'partial' | 'planned' }> = [
  { name: '0 · Arquitetura e documentação inicial', status: 'done' },
  { name: '1 · Estrutura do back-end e front-end', status: 'done' },
  { name: '2 · Autenticação e autorização', status: 'done' },
  { name: '3 · MongoDB e modelos de domínio', status: 'done' },
  { name: '4 · Kafka e ingestão de eventos', status: 'done' },
  { name: '5 · Simulador e dados sintéticos', status: 'done' },
  { name: '6 · Motor de detecção', status: 'done' },
  { name: '7 · Motor de risco', status: 'done' },
  { name: '+ · Auditoria automatizada de logs e GRC', status: 'done' },
  { name: '8 · Alertas e incidentes', status: 'planned' },
  { name: '9 · Proteção de dados', status: 'planned' },
  { name: '10 · Dashboard e laboratório visual', status: 'partial' },
  { name: '11 · Observabilidade', status: 'planned' },
  { name: '12 · Testes e DevSecOps', status: 'partial' },
  { name: '13 · GitHub Pages e modo demonstração', status: 'partial' },
  { name: '14 · Documentação, validação e entrega final', status: 'planned' },
];

export const PAINS = [
  {
    title: 'Sistemas com falhas de segurança',
    text: 'Serviços expostos, senhas fracas, redes sem segmentação e permissões que ninguém revisava. Problemas conhecidos que continuavam abertos porque ninguém os media.',
    answer: '14 detectores transformam essas falhas em achados com evidência, nível de risco e responsável.',
  },
  {
    title: 'Falta de automação',
    text: 'Auditorias montadas à mão, logs copiados para planilhas, relatórios refeitos a cada ciclo. Lento, caro e impossível de repetir do mesmo jeito.',
    answer: 'A auditoria roda sozinha (agendamento, API ou CLI) e entrega o relatório pronto em HTML, Markdown, JSON e CSV.',
  },
  {
    title: 'Medição insegura ou inexistente',
    text: 'Logs coletados mas nunca lidos, indicadores sem limite definido e riscos discutidos sem número para sustentar a conversa.',
    answer: '10 KRIs com limites versionados, matriz 5×5 e trilha de auditoria imutável: o risco passa a ser medido.',
  },
];
