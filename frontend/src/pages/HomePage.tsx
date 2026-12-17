import { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { GitHubIcon } from '../components/Layout';
import { CountUp, LevelBadge, Reveal, SectionHead } from '../components/ui';
import { DETECTORS, FRAMEWORKS, PAINS, REPO_URL, TECH_STACK } from '../data/site';
import { formatNumber, prefersReducedMotion } from '../lib/format';
import { externalOrigins, scenarioToGlobe } from '../lib/geo';
import { threatsToGlobe, timeAgo, useThreatIntel } from '../lib/threats';
import { useReport } from '../lib/report';
import { GlobeScene, SceneSlot } from '../three/Scene';
import { Icon } from '../components/Icon';

const PIPELINE = [
  { title: 'Coleta', text: 'Firewall (netfilter), DHCP, VPN/AD em ECS, NetFlow e inventário da CMDB, num único lote.' },
  { title: 'Normalização', text: 'Cada linha vira um evento ECS com data, hora, fuso, pessoa, ID, IP, porta, MAC, VLAN e protocolo.' },
  { title: 'Correlação', text: '14 detectores cruzam identidade, rede, inventário, geolocalização e tempo.' },
  { title: 'Risco', text: 'Matriz 5×5, 10 KRIs com limites, mapeamento ISO 27001, NIST CSF e MITRE ATT&CK.' },
  { title: 'Relatório', text: 'Sumário executivo, achados com evidência e plano de ação 5W2H prontos.' },
];

const FIELDS = [
  ['@timestamp', '2026-12-10 02:31:40 −03:00', 'Data, hora e fuso'],
  ['user.name / user.id', 'fernanda.lima · u-1001', 'A pessoa e seu identificador'],
  ['source.ip : port', '203.0.113.66 : 58268', 'IP e porta TCP de origem'],
  ['source.mac', '02:77:aa:00:66:01', 'Endereço MAC do dispositivo'],
  ['destination', '172.16.50.5 : 443 / TCP', 'Destino, porta e protocolo'],
  ['geo', 'Amsterdam / NL', 'Local derivado do IP (GeoIP)'],
  ['session.id', 'vpn-d1be7182', 'Sessão para rastrear a atividade'],
  ['evidence', 'auth.jsonl:25', 'Arquivo e linha de origem'],
];

export function HomePage() {
  const state = useReport();
  const report = state.status === 'ready' ? state.report : null;
  const origins = useMemo(() => (report ? externalOrigins(report) : []), [report]);
  const threats = useThreatIntel();
  const intel = threats.status === 'ready' && (threats.intel.arcs.length > 0 || threats.intel.origins.length > 0) ? threats.intel : null;
  const [choice, setChoice] = useState<'live' | 'scenario' | null>(null);
  const mode = choice ?? (intel ? 'live' : 'scenario');
  const globe = useMemo(
    () => (mode === 'live' && intel ? threatsToGlobe(intel) : scenarioToGlobe(origins)),
    [mode, intel, origins],
  );
  const animate = !prefersReducedMotion();
  const critical = report?.findings.filter((f) => f.riskLevel === 'CRITICAL').length ?? 6;
  const redKris = report?.kris.filter((k) => k.status === 'RED').length ?? 7;

  return (
    <>
      <section className="hero">
        <div className="hero-canvas">
          <SceneSlot fallback={<div className="hero-canvas-fallback" />}>
            <GlobeScene data={globe} animate={animate} />
          </SceneSlot>
        </div>
        <div className="container">
          <div className="hero-content">
            <div className="hero-badges">
              <span className="chip">Segurança da informação</span>
              <span className="chip">Risco cibernético</span>
              <span className="chip">ISO 27001 · NIST CSF · MITRE ATT&CK</span>
            </div>
            <h1>
              Monitoramento de segurança e <span className="grad">risco cibernético</span>
            </h1>
            <p className="lead">
              Plataforma de centro de operações de segurança para uma instituição financeira fictícia. Correlaciona eventos e logs
              de rede, detecta comportamentos suspeitos, calcula o risco de forma explicável e apoia a resposta a incidentes e a
              auditoria.
            </p>
            <div className="hero-actions">
              <Link className="btn btn-primary" to="/soc">
                Painel do SOC <Icon name="arrow-right" />
              </Link>
              <Link className="btn btn-ghost" to="/auditoria">
                Relatório de auditoria
              </Link>
              <a className="btn btn-ghost" href={REPO_URL} target="_blank" rel="noreferrer">
                <GitHubIcon /> Código-fonte
              </a>
            </div>
          </div>
        </div>
        <aside className="hero-legend" aria-label="Legenda do globo">
          {intel && (
            <div className="globe-toggle" role="tablist" aria-label="O que o globo mostra">
              <button type="button" role="tab" aria-selected={mode === 'live'} onClick={() => setChoice('live')}>
                <span className="live-dot" aria-hidden="true" /> Ataques reais
              </button>
              <button type="button" role="tab" aria-selected={mode === 'scenario'} onClick={() => setChoice('scenario')}>
                Cenário da auditoria
              </button>
            </div>
          )}
          {mode === 'live' && intel ? (
            <>
              <strong style={{ color: 'var(--text)' }}>
                {intel.arcs.length > 0 ? 'Origem → destino dos ataques' : 'De onde vêm os ataques agora'}
              </strong>
              <ul>
                {(intel.arcs.length > 0
                  ? intel.arcs.slice(0, 5).map((a) => ({ key: `${a.from.code}-${a.to.code}`, label: `${a.from.name} → ${a.to.name}`, value: `${a.share.toFixed(1)}%` }))
                  : intel.origins.slice(0, 6).map((o) => ({ key: o.code, label: o.name, value: `${formatNumber(o.attacks)} IPs` }))
                ).map((row) => (
                  <li key={row.key}>
                    <span>
                      <span style={{ color: '#ff7a45' }} aria-hidden="true">
                        <Icon name="circle" size={9} filled />
                      </span>{' '}
                      {row.label}
                    </span>
                    <span>{row.value}</span>
                  </li>
                ))}
              </ul>
              <p className="faint" style={{ margin: '0.5rem 0 0', fontSize: '0.72rem' }}>
                Fonte: {intel.sources.map((src) => src.name).join(', ')} · atualizado {timeAgo(intel.generatedAt)}.{' '}
                <Link to="/ameacas">
                  Ver painel <Icon name="arrow-right" />
                </Link>
              </p>
            </>
          ) : (
            origins.length > 0 && (
              <>
                <strong style={{ color: 'var(--text)' }}>Conexões externas observadas</strong>
                <ul>
                  {origins.map((o) => (
                    <li key={o.key}>
                      <span>
                        <span style={{ color: o.hostile ? '#ff4d5e' : 'var(--accent)' }} aria-hidden="true">
                          <Icon name={o.hostile ? 'diamond' : 'circle'} size={9} filled />
                        </span>{' '}
                        {o.city.replace(/\s*\(.*\)/, '')}/{o.country}
                      </span>
                      <span>
                        {o.events} ev. {o.hostile ? '· hostil' : ''}
                      </span>
                    </li>
                  ))}
                </ul>
              </>
            )
          )}
        </aside>
        <div className="globe-hint" aria-hidden="true">
          <Icon name="rotate-ccw" /> Arraste para girar o globo
        </div>
        <div className="scroll-cue" aria-hidden="true">
          <Icon name="chevron-down" size={18} />
        </div>
      </section>

      <section className="section-tight">
        <div className="container">
          <Reveal>
            <div className="stats">
              <div className="stat">
                <div className="stat-value">
                  <CountUp value={report?.parsedRecords ?? 410} />
                </div>
                <div className="stat-label">eventos normalizados em 5 fontes</div>
              </div>
              <div className="stat">
                <div className="stat-value">
                  <CountUp value={14} />
                </div>
                <div className="stat-label">detectores mapeados ao ATT&CK</div>
              </div>
              <div className="stat">
                <div className="stat-value">
                  <CountUp value={report?.findings.length ?? 15} />
                </div>
                <div className="stat-label">achados, {critical} críticos</div>
              </div>
              <div className="stat">
                <div className="stat-value">
                  <CountUp value={redKris} />
                  <span className="faint" style={{ fontSize: '0.55em' }}>
                    /10
                  </span>
                </div>
                <div className="stat-label">KRIs em vermelho</div>
              </div>
              <div className="stat">
                <div className="stat-value">
                  <CountUp value={report?.overallRiskScore ?? 100} />
                </div>
                <div className="stat-label" style={{ display: 'flex', gap: '0.4rem', alignItems: 'center', flexWrap: 'wrap' }}>
                  risco global <LevelBadge level={report?.overallRiskLevel ?? 'CRITICAL'} />
                </div>
              </div>
            </div>
          </Reveal>
        </div>
      </section>

      <section className="section">
        <div className="container">
          <SectionHead eyebrow="Motivação" title="Problemas observados na prática">
            Em trabalhos, projetos e estágios, os mesmos problemas se repetiam. O CoopShield SOC foi planejado para tratar cada
            um deles com engenharia, automação e medição.
          </SectionHead>
          <div className="grid grid-3">
            {PAINS.map((pain, i) => (
              <Reveal key={pain.title} delay={i * 120}>
                <article className="card card-hover pain" style={{ height: '100%' }}>
                  <div className="mono small" style={{ color: 'var(--status-serious)' }}>
                    problema 0{i + 1}
                  </div>
                  <h3>{pain.title}</h3>
                  <p className="muted" style={{ margin: 0 }}>
                    {pain.text}
                  </p>
                  <p className="pain-answer" style={{ margin: 0 }}>
                    {pain.answer}
                  </p>
                </article>
              </Reveal>
            ))}
          </div>
        </div>
      </section>

      <section className="section" style={{ background: 'linear-gradient(180deg, transparent, var(--bg-2) 30%, transparent)' }}>
        <div className="container">
          <SectionHead eyebrow="Como funciona" title="Da coleta dos logs ao plano de ação">
            A auditoria roda por agendamento (a cada 15 minutos), pela API REST ou pela CLI num pipeline. O resultado é
            determinístico: os mesmos logs geram sempre o mesmo relatório.
          </SectionHead>
          <div className="pipeline">
            {PIPELINE.map((step, i) => (
              <Reveal key={step.title} delay={i * 90}>
                <div className="card pipeline-step" style={{ height: '100%' }}>
                  <div className="num">0{i + 1}</div>
                  <h3 style={{ marginTop: '0.4rem' }}>{step.title}</h3>
                  <p className="small muted" style={{ margin: 0 }}>
                    {step.text}
                  </p>
                </div>
              </Reveal>
            ))}
          </div>
        </div>
      </section>

      <section className="section">
        <div className="container grid grid-2" style={{ alignItems: 'center', gap: '3rem' }}>
          <SectionHead eyebrow="O que é analisado" title="Contexto de cada evento: quem, quando, onde e como">
            Formatos diferentes (syslog, JSON, CSV) viram um modelo único no Elastic Common Schema. É isso que permite cruzar uma
            falha de login na VPN com o MAC que recebeu IP no DHCP e com o fluxo que saiu pelo firewall.
          </SectionHead>
          <Reveal delay={150}>
            <div className="card" style={{ padding: 0, overflow: 'hidden' }}>
              <div className="mono small" style={{ padding: '0.8rem 1.2rem', borderBottom: '1px solid var(--border)', color: 'var(--text-3)' }}>
                evento normalizado · auth.jsonl:25
              </div>
              <dl style={{ margin: 0 }}>
                {FIELDS.map(([field, value, meaning]) => (
                  <div
                    key={field}
                    style={{
                      display: 'grid',
                      gridTemplateColumns: 'minmax(120px, 0.9fr) 1.2fr',
                      gap: '0.75rem',
                      padding: '0.6rem 1.2rem',
                      borderBottom: '1px solid var(--border)',
                    }}
                  >
                    <dt className="mono small" style={{ color: 'var(--accent)' }}>
                      {field}
                    </dt>
                    <dd style={{ margin: 0 }}>
                      <div className="mono small">{value}</div>
                      <div className="faint" style={{ fontSize: '0.78rem' }}>
                        {meaning}
                      </div>
                    </dd>
                  </div>
                ))}
              </dl>
            </div>
          </Reveal>
        </div>
      </section>

      <section className="section" style={{ background: 'linear-gradient(180deg, transparent, var(--bg-2) 30%, transparent)' }}>
        <div className="container">
          <SectionHead eyebrow="Detecção" title="14 detectores com técnica, controle e evidência">
            Regras determinísticas e explicáveis: cada achado informa a condição acionada, as linhas de log que a comprovam e as hipóteses de falso positivo.
          </SectionHead>
          <div className="grid grid-4">
            {DETECTORS.map((d, i) => (
              <Reveal key={d.id} delay={(i % 4) * 70}>
                <article className="card card-hover" style={{ height: '100%', padding: '1.2rem' }}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', gap: '0.5rem' }}>
                    <span className="mono small faint">{d.id}</span>
                    <span className="chip">{d.mitre}</span>
                  </div>
                  <h3 style={{ margin: '0.5rem 0 0.35rem', fontSize: '1.02rem' }}>{d.name}</h3>
                  <p className="small muted" style={{ marginBottom: '0.6rem' }}>
                    {d.signal}
                  </p>
                  <span className="chip">ISO {d.iso}</span>
                </article>
              </Reveal>
            ))}
          </div>
        </div>
      </section>

      <section className="section">
        <div className="container grid grid-2" style={{ gap: '3rem' }}>
          <div>
            <SectionHead eyebrow="Governança" title="Alinhamento com risco, auditoria e conformidade">
              Os achados técnicos são traduzidos para os frameworks que as áreas de risco cibernético, auditoria e conformidade
              usam no dia a dia.
            </SectionHead>
            <Reveal>
              <Link className="btn btn-ghost" to="/risco">
                Ver matriz, KRIs e registro de riscos <Icon name="arrow-right" />
              </Link>
            </Reveal>
          </div>
          <div className="grid" style={{ gap: '0.75rem' }}>
            {FRAMEWORKS.map((f, i) => (
              <Reveal key={f.name} delay={i * 60}>
                <div className="card" style={{ padding: '0.9rem 1.2rem', display: 'flex', gap: '1rem', alignItems: 'baseline', flexWrap: 'wrap' }}>
                  <strong style={{ minWidth: 170 }}>{f.name}</strong>
                  <span className="small muted">{f.detail}</span>
                </div>
              </Reveal>
            ))}
          </div>
        </div>
      </section>

      <section className="section" style={{ background: 'linear-gradient(180deg, transparent, var(--bg-2) 30%, transparent)' }}>
        <div className="container">
          <SectionHead eyebrow="Tecnologias" title="Tecnologias e ferramentas utilizadas" />
          <div className="grid grid-3">
            {TECH_STACK.map((group, i) => (
              <Reveal key={group.group} delay={i * 80}>
                <div className="card" style={{ height: '100%' }}>
                  <h3>{group.group}</h3>
                  <div className="chips">
                    {group.items.map((item) => (
                      <span className="chip" key={item}>
                        {item}
                      </span>
                    ))}
                  </div>
                </div>
              </Reveal>
            ))}
          </div>
        </div>
      </section>

      <section className="section">
        <div className="container">
          <Reveal>
            <div className="callout" style={{ textAlign: 'center', padding: 'clamp(2rem, 5vw, 3.5rem)' }}>
              <div className="eyebrow" style={{ justifyContent: 'center' }}>
                Cenário de exemplo
              </div>
              <h2>Uma madrugada, {formatNumber(report?.parsedRecords ?? 410)} eventos, 6 fases de ataque.</h2>
              <p className="lead" style={{ marginInline: 'auto' }}>
                Varredura de portas, password spraying, credencial comprometida, movimentação lateral e exfiltração de 2,29 GB. A
                análise reconstrói a sequência a partir dos logs.
              </p>
              <div className="hero-actions" style={{ justifyContent: 'center' }}>
                <Link className="btn btn-primary" to="/ataque">
                  Anatomia do ataque <Icon name="arrow-right" />
                </Link>
                <Link className="btn btn-ghost" to="/auditoria">
                  Abrir o relatório
                </Link>
              </div>
            </div>
          </Reveal>
        </div>
      </section>
    </>
  );
}
