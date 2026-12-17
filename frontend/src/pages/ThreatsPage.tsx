import { useMemo } from 'react';
import { Link } from 'react-router-dom';
import { BarList } from '../components/charts';
import { Reveal, SectionHead } from '../components/ui';
import { formatNumber, prefersReducedMotion } from '../lib/format';
import { THREATS_URL, threatsToGlobe, timeAgo, useThreatIntel } from '../lib/threats';
import { GlobeScene, SceneSlot } from '../three/Scene';
import { Icon } from '../components/Icon';

/** Servico tipico de cada porta, para ler a tabela sem decorar numeros. */
const PORT_SERVICE: Record<number, string> = {
  21: 'FTP',
  22: 'SSH',
  23: 'Telnet · IoT/Mirai',
  25: 'SMTP',
  80: 'HTTP',
  81: 'HTTP alt. · câmeras',
  443: 'HTTPS',
  445: 'SMB (Windows)',
  1433: 'SQL Server',
  2222: 'SSH alt.',
  3306: 'MySQL',
  3389: 'RDP',
  5060: 'SIP (VoIP)',
  5555: 'ADB · Android',
  5900: 'VNC',
  6379: 'Redis',
  7547: 'TR-069 · roteadores',
  8000: 'HTTP alt. · painéis',
  8080: 'HTTP proxy',
  8443: 'HTTPS alt.',
  9000: 'Painéis web',
  9200: 'Elasticsearch',
};

export function ThreatsPage() {
  const state = useThreatIntel();
  const intel = state.status === 'ready' ? state.intel : null;
  const globe = useMemo(() => (intel ? threatsToGlobe(intel) : null), [intel]);
  const animate = !prefersReducedMotion();
  const totalIps = intel?.origins.reduce((sum, o) => sum + o.attacks, 0) ?? 0;

  return (
    <>
      <header className="page-head">
        <div className="container">
          <div className="eyebrow">
            <span className="live-dot" aria-hidden="true" /> Inteligência de ameaças
          </div>
          <h1>Panorama de ameaças</h1>
          <p className="lead">
            Dados públicos de redes de sensores e honeypots, coletados automaticamente a cada hora: origens e destinos dos
            ataques, serviços visados e volume.
          </p>
          {intel && (
            <p className="small faint" style={{ marginTop: '0.75rem' }}>
              Atualizado {timeAgo(intel.generatedAt)} · {new Date(intel.generatedAt).toLocaleString('pt-BR')}
            </p>
          )}
        </div>
      </header>

      {state.status === 'loading' && <div className="container loader">Carregando dados de ameaças…</div>}
      {state.status === 'error' && (
        <div className="container loader">
          <p className="muted">
            Não foi possível carregar <span className="mono">{THREATS_URL}</span>. Rode <span className="mono">npm run fetch:threats</span>.
          </p>
        </div>
      )}

      {intel && globe && (
        <>
          <section className="section-tight">
            <div className="container">
              <div className="card threat-globe">
                <div className="threat-globe-canvas">
                  <SceneSlot fallback={<div className="hero-canvas-fallback" />}>
                    <GlobeScene data={globe} animate={animate} framing="center" />
                  </SceneSlot>
                </div>
                <div className="threat-globe-legend">
                  <div className="small muted">
                    <Icon name="rotate-ccw" /> Arraste para girar o globo
                  </div>
                  <div>
                    <span className="legend-swatch" style={{ background: '#ff7a45' }} aria-hidden="true" />
                    <strong>Colunas</strong>
                    <span className="small muted"> altura = volume de IPs atacantes no país (escala log)</span>
                  </div>
                  <div>
                    <span className="legend-swatch legend-line" aria-hidden="true" />
                    <strong>Arcos</strong>
                    <span className="small muted">
                      {intel.arcs.length > 0
                        ? ' origem → destino dos ataques de camada 7 (Cloudflare Radar), espessura = participação'
                        : ' origem → destino aparecem quando o token do Cloudflare Radar está configurado'}
                    </span>
                  </div>
                </div>
              </div>
            </div>
          </section>

          <section className="section-tight">
            <div className="container">
              <div className="stats">
                <div className="stat">
                  <div className="stat-value">{formatNumber(totalIps)}</div>
                  <div className="stat-label">IPs atacantes geolocalizados</div>
                </div>
                <div className="stat">
                  <div className="stat-value">{intel.origins.length}</div>
                  <div className="stat-label">países de origem no ranking</div>
                </div>
                <div className="stat">
                  <div className="stat-value">{intel.arcs.length || '—'}</div>
                  <div className="stat-label">rotas origem → destino</div>
                </div>
                <div className="stat">
                  <div className="stat-value">{intel.ports[0]?.port ?? '—'}</div>
                  <div className="stat-label">porta mais visada ({PORT_SERVICE[intel.ports[0]?.port ?? 0] ?? 'desconhecida'})</div>
                </div>
              </div>
            </div>
          </section>

          <section className="section-tight">
            <div className="container grid grid-2" style={{ gap: '1.5rem' }}>
              <Reveal>
                <div className="card" style={{ height: '100%' }}>
                  <h3>Países de origem</h3>
                  <p className="small muted">IPs distintos reportados por atacar servidores nas últimas 48 h.</p>
                  <BarList
                    data={intel.origins.slice(0, 12).map((o) => ({
                      key: o.name,
                      value: o.attacks,
                      note: Object.entries(o.byCategory)
                        .sort((a, b) => b[1] - a[1])
                        .slice(0, 3)
                        .map(([id, n]) => `${intel.categories.find((c) => c.id === id)?.label ?? id}: ${formatNumber(n)}`)
                        .join(' · '),
                    }))}
                  />
                </div>
              </Reveal>
              <Reveal delay={120}>
                <div className="card" style={{ height: '100%' }}>
                  <h3>Tipo de ataque</h3>
                  <p className="small muted">Serviço que o IP atacou (um IP pode aparecer em mais de um tipo).</p>
                  <BarList
                    color="var(--series-2)"
                    data={[...intel.categories].sort((a, b) => b.ips - a.ips).map((c) => ({ key: c.label, value: c.ips }))}
                  />
                </div>
              </Reveal>
            </div>
          </section>

          {intel.arcs.length > 0 && (
            <section className="section-tight">
              <div className="container">
                <Reveal>
                  <div className="card">
                    <h3>Rotas de ataque (camada 7)</h3>
                    <p className="small muted">Participação de cada par origem → destino no total de requisições mitigadas.</p>
                    <BarList
                      format={(v) => `${v.toFixed(2)}%`}
                      color="var(--series-2)"
                      data={intel.arcs.slice(0, 15).map((a) => ({ key: `${a.from.name} → ${a.to.name}`, value: a.share }))}
                    />
                  </div>
                </Reveal>
              </div>
            </section>
          )}

          <section className="section-tight">
            <div className="container grid grid-2" style={{ gap: '1.5rem' }}>
              <Reveal>
                <div className="card" style={{ height: '100%' }}>
                  <h3>Portas mais visadas</h3>
                  <p className="small muted">Rede mundial de sensores do SANS ISC (DShield).</p>
                  <div className="table-wrap">
                    <table className="ports-table">
                      <thead>
                        <tr>
                          <th>Porta</th>
                          <th>Serviço</th>
                          <th style={{ textAlign: 'right' }}>Registros</th>
                          <th style={{ textAlign: 'right' }}>Origens</th>
                        </tr>
                      </thead>
                      <tbody>
                        {intel.ports.map((p) => (
                          <tr key={p.port}>
                            <td className="mono">{p.port}</td>
                            <td>{PORT_SERVICE[p.port] ?? '—'}</td>
                            <td className="mono" style={{ textAlign: 'right' }}>
                              {formatNumber(p.records)}
                            </td>
                            <td className="mono" style={{ textAlign: 'right' }}>
                              {formatNumber(p.sources)}
                            </td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                </div>
              </Reveal>
              <Reveal delay={120}>
                <div className="card" style={{ height: '100%' }}>
                  <h3>Por que isso importa para risco</h3>
                  <ul className="small muted" style={{ paddingLeft: '1.1rem', display: 'grid', gap: '0.5rem' }}>
                    <li>
                      Telnet e SSH expostos continuam no topo: serviço de gerência aberto para a internet é risco alto em qualquer
                      matriz. Controle ISO 27001 A.8.20 (segurança de redes).
                    </li>
                    <li>
                      Força bruta em e-mail e login web confirma o valor de MFA e de bloqueio por tentativas (A.5.17, A.8.5), os mesmos
                      sinais que os detectores de spraying da auditoria procuram.
                    </li>
                    <li>
                      O país de origem não é atribuição: atacantes usam VPS, proxies e máquinas comprometidas. O dado serve para
                      tendência e priorização, não para bloquear um país inteiro.
                    </li>
                  </ul>
                  <Link className="btn btn-ghost" to="/ataque" style={{ marginTop: '0.5rem' }}>
                    Ver a anatomia de um ataque <Icon name="arrow-right" />
                  </Link>
                </div>
              </Reveal>
            </div>
          </section>

          <section className="section">
            <div className="container">
              <SectionHead eyebrow="Fontes e método" title="Origem e tratamento dos dados">
                Um script (<span className="mono">scripts/fetch-threat-intel.mjs</span>) roda no GitHub Actions a cada hora, antes do
                build do site, e grava um snapshot JSON. Nenhuma chave fica no navegador e nenhum dado pessoal é coletado.
              </SectionHead>
              <div className="grid grid-3">
                {intel.sources.map((src, i) => (
                  <Reveal key={src.id} delay={i * 80}>
                    <a className="card card-hover" href={src.url} target="_blank" rel="noreferrer" style={{ display: 'block', height: '100%' }}>
                      <h3>{src.name}</h3>
                      <p className="small muted">{src.description}</p>
                      <span className="chip">{src.license}</span>
                    </a>
                  </Reveal>
                ))}
              </div>
            </div>
          </section>
        </>
      )}
    </>
  );
}
