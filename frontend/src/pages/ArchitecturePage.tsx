import { useState } from 'react';
import { Reveal, SectionHead } from '../components/ui';
import { blob } from '../data/site';
import { prefersReducedMotion } from '../lib/format';
import { NetworkScene, SceneSlot } from '../three/Scene';
import { Icon } from '../components/Icon';

const MODULES = [
  ['identity · accesscontrol', 'Autenticação JWT e RBAC por perfil (analista, gestor SOC, auditor, TI, colaborador).'],
  ['eventingestion', 'Recebe eventos e publica no Kafka com validação e idempotência.'],
  ['eventnormalization', 'Normaliza para um modelo comum e tokeniza dados sensíveis.'],
  ['detection', 'Regras explicáveis em YAML mapeadas ao MITRE ATT&CK, gerando alertas.'],
  ['risk', 'Score de risco determinístico e explicável por alerta (fatores ponderados).'],
  ['logaudit', 'Auditoria automatizada de logs: parsers, 14 detectores, KRIs, matriz e relatórios.'],
  ['audit', 'Trilha de auditoria imutável da própria plataforma (quem fez o quê, quando).'],
  ['simulation', 'Gerador de cenários sintéticos determinísticos para testes e demonstração.'],
];

const SEGMENTS = [
  ['VLAN 10', '10.10.10.0/24', 'Servidores: DC, arquivos, core, banco, backup', 'Alta'],
  ['VLAN 20', '10.10.20.0/24', 'Estações de atendimento', 'Média'],
  ['VLAN 30', '10.10.30.0/24', 'Estações do financeiro', 'Média'],
  ['VLAN 40', '10.10.40.0/24', 'Estações de TI', 'Média-alta'],
  ['VLAN 50', '172.16.50.0/24', 'DMZ: VPN, web, bastion RDP', 'Exposta'],
  ['VLAN 99', '10.10.99.0/24', 'Quarentena / visitantes: só internet', 'Não confiável'],
  ['Pool VPN', '10.10.200.0/24', 'Clientes remotos: sem SMB/RDP direto', 'Condicional'],
];

export function ArchitecturePage() {
  const [attack, setAttack] = useState(true);
  const [labels, setLabels] = useState(true);
  const animate = !prefersReducedMotion();
  return (
    <>
      <header className="page-head">
        <div className="container">
          <div className="eyebrow">Arquitetura</div>
          <h1>Arquitetura de rede e de software</h1>
          <p className="lead">
            Rede de referência com LAN segmentada em VLANs, DMZ, VPN e enlaces WAN redundantes, origem dos logs auditados pela
            plataforma.
          </p>
        </div>
      </header>

      <section className="section-tight">
        <div className="container">
          <div className="toolbar">
            <label className="chip" style={{ cursor: 'pointer' }}>
              <input type="checkbox" checked={attack} onChange={(e) => setAttack(e.target.checked)} /> Mostrar caminho do ataque
            </label>
            <label className="chip" style={{ cursor: 'pointer' }}>
              <input type="checkbox" checked={labels} onChange={(e) => setLabels(e.target.checked)} /> Rótulos
            </label>
            <span className="legend">
              <span>
                <span style={{ color: '#36e0c8' }}><Icon name="circle" size={10} filled /></span> tráfego legítimo
              </span>
              <span>
                <span style={{ color: '#ff4d5e' }}><Icon name="diamond" size={10} filled /></span> fluxo do ataque
              </span>
            </span>
          </div>
          <div className="scene-box">
            <SceneSlot fallback={<div className="loader">Visualização 3D indisponível neste navegador.</div>}>
              <NetworkScene showAttack={attack} showLabels={labels} animate={animate} />
            </SceneSlot>
            <div className="scene-hint">Arraste para girar · role para aproximar</div>
          </div>
        </div>
      </section>

      <section className="section">
        <div className="container grid grid-2" style={{ gap: '2.5rem' }}>
          <div>
            <SectionHead eyebrow="Segmentação" title="Níveis de confiança por VLAN">
              A política entre segmentos é deny-by-default. Quando um fluxo viola a matriz, um detector abre um achado: VLAN 99
              alcançando servidores (LA-011), SMB a partir do pool VPN (LA-012), serviço admin exposto (LA-004).
            </SectionHead>
            <Reveal>
              <a className="btn btn-ghost" href={blob('docs/grc/network-architecture.md')} target="_blank" rel="noreferrer">
                Topologia, TCP/IP e matriz de fluxos <Icon name="arrow-up-right" />
              </a>
            </Reveal>
          </div>
          <Reveal>
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Segmento</th>
                    <th>Sub-rede</th>
                    <th>Função</th>
                    <th>Confiança</th>
                  </tr>
                </thead>
                <tbody>
                  {SEGMENTS.map(([name, net, role, trust]) => (
                    <tr key={name}>
                      <td className="nowrap">
                        <strong>{name}</strong>
                      </td>
                      <td className="mono small">{net}</td>
                      <td className="small">{role}</td>
                      <td className="small nowrap" style={{ color: trust === 'Não confiável' ? 'var(--status-critical)' : undefined }}>
                        {trust === 'Não confiável' ? <Icon name="circle-x" className="icon-lead" /> : null}
                        {trust}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </Reveal>
        </div>
      </section>

      <section className="section" style={{ background: 'linear-gradient(180deg, transparent, var(--bg-2) 30%, transparent)' }}>
        <div className="container">
          <SectionHead eyebrow="Software" title="Monólito modular, hexagonal e orientado a eventos">
            Java 21 e Spring Boot 3.5, com domínio isolado de infraestrutura (portas e adaptadores), Kafka entre os estágios do pipeline
            e MongoDB para persistência. Cada decisão está registrada em ADRs.
          </SectionHead>
          <div className="grid grid-4">
            {MODULES.map(([name, text], i) => (
              <Reveal key={name} delay={(i % 4) * 70}>
                <div className="card card-hover" style={{ height: '100%', padding: '1.2rem' }}>
                  <div className="mono" style={{ color: 'var(--accent)', fontSize: '0.9rem' }}>
                    {name}
                  </div>
                  <p className="small muted" style={{ margin: '0.5rem 0 0' }}>
                    {text}
                  </p>
                </div>
              </Reveal>
            ))}
          </div>
          <Reveal>
            <p className="small faint" style={{ marginTop: '1.5rem' }}>
              Diagramas completos em{' '}
              <a href={blob('docs/architecture/overview.md')} target="_blank" rel="noreferrer">
                docs/architecture/overview.md
              </a>{' '}
              e decisões em{' '}
              <a href={blob('docs/adr/ADR-016-auditoria-automatizada-de-logs.md')} target="_blank" rel="noreferrer">
                ADR-016 (auditoria de logs)
              </a>
              .
            </p>
          </Reveal>
        </div>
      </section>
    </>
  );
}
