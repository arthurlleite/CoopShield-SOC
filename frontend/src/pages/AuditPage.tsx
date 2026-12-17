import { useMemo, useState } from 'react';
import { BarList, KriCard, RiskMatrix, TimelineChart } from '../components/charts';
import { EventsTable } from '../components/EventsTable';
import { LevelBadge, Reveal } from '../components/ui';
import { blob, tree } from '../data/site';
import { LEVELS, levelStyle, formatBytes, formatDate, formatDateTime, formatNumber, formatShortTime, phaseShort } from '../lib/format';
import { REPORT_HTML_URL, REPORT_URL, useReport, type Finding, type LogAuditReport, type RiskLevel } from '../lib/report';
import { Icon } from '../components/Icon';

const TABS = [
  ['overview', 'Visão geral'],
  ['findings', 'Achados'],
  ['kris', 'KRIs'],
  ['timeline', 'Linha do tempo'],
  ['plan', 'Plano de ação'],
  ['people', 'Pessoas'],
  ['network', 'Rede'],
  ['events', 'Eventos'],
] as const;
type Tab = (typeof TABS)[number][0];

export function AuditPage() {
  const state = useReport();
  const [tab, setTab] = useState<Tab>('overview');

  return (
    <>
      <header className="page-head">
        <div className="container">
          <div className="eyebrow">Auditoria automatizada de logs</div>
          <h1>Relatório de auditoria</h1>
          <p className="lead">
            Gerado pelo módulo <code>logaudit</code> do backend a partir dos logs sintéticos de um dia inteiro. É o mesmo JSON que a
            API devolve, aqui renderizado no navegador, sem servidor.
          </p>
          <div className="hero-actions" style={{ marginTop: '1.25rem' }}>
            <a className="btn btn-primary" href={REPORT_HTML_URL} target="_blank" rel="noreferrer">
              Relatório HTML completo <Icon name="arrow-up-right" />
            </a>
            <a className="btn btn-ghost" href={REPORT_URL} download>
              JSON
            </a>
            <a className="btn btn-ghost" href={tree('samples/log-audit')} target="_blank" rel="noreferrer">
              Logs de entrada, CSV e NDJSON <Icon name="arrow-up-right" />
            </a>
          </div>
        </div>
      </header>
      <div className="container" style={{ paddingBottom: '5rem' }}>
        {state.status === 'loading' && <div className="loader">Carregando relatório…</div>}
        {state.status === 'error' && (
          <div className="card">Não foi possível carregar o relatório ({state.message}).</div>
        )}
        {state.status === 'ready' && (
          <>
            <div className="tabs" role="tablist" aria-label="Seções do relatório">
              {TABS.map(([key, label]) => (
                <button key={key} role="tab" aria-selected={tab === key} onClick={() => setTab(key)}>
                  {label}
                </button>
              ))}
            </div>
            <div style={{ marginTop: '2rem' }} role="tabpanel">
              <TabContent tab={tab} report={state.report} onNavigate={setTab} />
            </div>
          </>
        )}
      </div>
    </>
  );
}

function TabContent({ tab, report, onNavigate }: { tab: Tab; report: LogAuditReport; onNavigate: (t: Tab) => void }) {
  switch (tab) {
    case 'overview':
      return <Overview report={report} onNavigate={onNavigate} />;
    case 'findings':
      return <Findings findings={report.findings} />;
    case 'kris':
      return (
        <div className="grid grid-3">
          {report.kris.map((k) => (
            <KriCard key={k.id} kri={k} />
          ))}
        </div>
      );
    case 'timeline':
      return <TimelineTab report={report} />;
    case 'plan':
      return <ActionPlan report={report} />;
    case 'people':
      return <People report={report} />;
    case 'network':
      return <Network report={report} />;
    case 'events':
      return <EventsTable records={report.records} />;
  }
}

function Overview({ report, onNavigate }: { report: LogAuditReport; onNavigate: (t: Tab) => void }) {
  const counts = (['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'] as RiskLevel[]).map((l) => ({
    level: l,
    n: report.findings.filter((f) => f.riskLevel === l).length,
  }));
  return (
    <div className="grid" style={{ gap: '1.5rem' }}>
      <div className="grid grid-2">
        <Reveal>
          <div className="card" style={{ ...levelStyle(report.overallRiskLevel), height: '100%' }}>
            <div className="small faint">Risco global</div>
            <div style={{ display: 'flex', alignItems: 'baseline', gap: '0.6rem', flexWrap: 'wrap' }}>
              <span style={{ fontSize: 'clamp(3.5rem, 8vw, 5.5rem)', fontWeight: 800, letterSpacing: '-0.04em', lineHeight: 1 }}>
                {report.overallRiskScore}
              </span>
              <span className="faint">/ 100</span>
              <LevelBadge level={report.overallRiskLevel} />
            </div>
            <div className="legend" style={{ marginTop: '1rem' }}>
              {counts.map(({ level, n }) => (
                <span key={level}>
                  <span style={{ color: LEVELS[level].color }} aria-hidden="true">
                    <Icon name={LEVELS[level].icon} />
                  </span>
                  {n} {LEVELS[level].label.toLowerCase()}
                  {n === 1 ? '' : 's'}
                </span>
              ))}
            </div>
            <dl className="kv">
              <dt>Período</dt>
              <dd>
                {formatDateTime(report.periodStart)} → {formatShortTime(report.periodEnd)} ({report.timezone})
              </dd>
              <dt>Linhas</dt>
              <dd>
                {formatNumber(report.totalLines)} lidas · {formatNumber(report.parsedRecords)} eventos · {report.parseErrors} ilegíveis
              </dd>
              <dt>Inventário</dt>
              <dd>{report.assetsInInventory} ativos na CMDB</dd>
              <dt>Gerado</dt>
              <dd>
                {formatDateTime(report.generatedAt)} · {report.trigger} · {report.generatedBy}
              </dd>
            </dl>
          </div>
        </Reveal>
        <Reveal delay={100}>
          <div className="card" style={{ height: '100%' }}>
            <h3>Matriz de risco (probabilidade × impacto)</h3>
            <RiskMatrix findings={report.findings} />
          </div>
        </Reveal>
      </div>

      <Reveal>
        <div className="card">
          <h3>Sumário executivo</h3>
          {report.executiveSummary.map((p, i) => (
            <p key={i} className={i === 0 ? '' : 'muted'}>
              {p}
            </p>
          ))}
          <button className="btn btn-ghost" onClick={() => onNavigate('findings')}>
            Ver os {report.findings.length} achados <Icon name="arrow-right" />
          </button>
        </div>
      </Reveal>

      <Reveal>
        <h3>Fontes auditadas</h3>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Arquivo</th>
                <th>Formato detectado</th>
                <th className="num">Linhas</th>
                <th className="num">Eventos</th>
                <th className="num">Erros</th>
              </tr>
            </thead>
            <tbody>
              {report.sources.map((s) => (
                <tr key={s.name}>
                  <td className="mono">{s.name}</td>
                  <td>{s.detectedFormat}</td>
                  <td className="num">{s.totalLines}</td>
                  <td className="num">{s.parsedRecords}</td>
                  <td className="num" style={{ color: s.parseErrors ? 'var(--status-serious)' : undefined }}>
                    {s.parseErrors}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Reveal>

      <Reveal>
        <h3>Cobertura de controles ISO/IEC 27001:2022</h3>
        <div className="card">
          <BarList
            data={report.controlCoverage.slice(0, 12).map((c) => ({ key: c.control, value: c.findingCount, note: c.findingIds.join(', ') }))}
            format={(v) => `${v} achado${v === 1 ? '' : 's'}`}
          />
        </div>
      </Reveal>
    </div>
  );
}

function Findings({ findings }: { findings: Finding[] }) {
  const [level, setLevel] = useState<'ALL' | RiskLevel>('ALL');
  const shown = findings.filter((f) => level === 'ALL' || f.riskLevel === level);
  return (
    <>
      <div className="toolbar">
        <select className="select" value={level} aria-label="Filtrar por nível" onChange={(e) => setLevel(e.target.value as typeof level)}>
          <option value="ALL">Todos os níveis</option>
          {(['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'] as RiskLevel[]).map((l) => (
            <option key={l} value={l}>
              {LEVELS[l].label}
            </option>
          ))}
        </select>
        <span className="small faint">{shown.length} achado(s) · clique para ver evidências</span>
      </div>
      <div className="grid" style={{ gap: '0.75rem' }}>
        {shown.map((f) => (
          <FindingCard key={f.id} finding={f} />
        ))}
      </div>
    </>
  );
}

function FindingCard({ finding: f }: { finding: Finding }) {
  return (
    <details className="card finding" style={levelStyle(f.riskLevel)}>
      <summary>
        <div>
          <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap', marginBottom: '0.35rem' }}>
            <span className="mono small faint">
              {f.id} · {f.detectorId}
            </span>
            <LevelBadge level={f.riskLevel} score={f.riskScore} />
            <span className="chip">{f.mitreTechnique.split(' ')[0]}</span>
            <span className="chip">{phaseShort(f.killChainPhase)}</span>
          </div>
          <strong>{f.title}</strong>
        </div>
        <span className="chev" aria-hidden="true">
          ›
        </span>
      </summary>
      <p className="muted" style={{ marginTop: '1rem' }}>
        {f.description}
      </p>
      <dl className="kv">
        <dt>Categoria</dt>
        <dd>{f.category}</dd>
        <dt>Cálculo</dt>
        <dd>
          Probabilidade {f.likelihood} × Impacto {f.impact} = {f.riskScore}/25
        </dd>
        <dt>MITRE ATT&CK</dt>
        <dd>
          {f.mitreTechnique} · {f.mitreTactic}
        </dd>
        <dt>ISO 27001</dt>
        <dd>{f.isoControls.join('; ')}</dd>
        <dt>NIST CSF 2.0</dt>
        <dd>{f.nistCsf.join(', ')}</dd>
        {f.affectedUsers.length > 0 && (
          <>
            <dt>Usuários</dt>
            <dd>{f.affectedUsers.join(', ')}</dd>
          </>
        )}
        {f.affectedIps.length > 0 && (
          <>
            <dt>IPs</dt>
            <dd className="mono">{f.affectedIps.join(', ')}</dd>
          </>
        )}
        {f.affectedAssets.length > 0 && (
          <>
            <dt>Ativos / MACs</dt>
            <dd className="mono">{f.affectedAssets.join(', ')}</dd>
          </>
        )}
        <dt>Janela</dt>
        <dd>
          {formatDateTime(f.firstSeen)} → {formatDateTime(f.lastSeen)}
        </dd>
        <dt>Recomendação</dt>
        <dd>{f.recommendation}</dd>
        <dt>Falso positivo?</dt>
        <dd className="muted">{f.falsePositiveNotes}</dd>
      </dl>
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Evidência</th>
              <th>Hora</th>
              <th>Evento</th>
            </tr>
          </thead>
          <tbody>
            {f.evidence.map((e) => (
              <tr key={e.reference + e.timestamp}>
                <td className="mono nowrap">{e.reference}</td>
                <td className="mono nowrap">{formatShortTime(e.timestamp)}</td>
                <td className="mono small">{e.summary}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {f.evidenceCount > f.evidence.length && (
        <p className="small faint" style={{ marginTop: '0.5rem' }}>
          Mostrando {f.evidence.length} de {f.evidenceCount} evidências (o relatório limita a amostra por achado).
        </p>
      )}
    </details>
  );
}

function TimelineTab({ report }: { report: LogAuditReport }) {
  return (
    <div className="grid" style={{ gap: '1.5rem' }}>
      <div className="card">
        <h3>Achados ao longo do dia, por fase da Cyber Kill Chain</h3>
        <TimelineChart entries={report.timeline} />
      </div>
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Data/hora</th>
              <th>Achado</th>
              <th>Nível</th>
              <th>Fase</th>
              <th>Evento</th>
            </tr>
          </thead>
          <tbody>
            {report.timeline.map((t) => (
              <tr key={t.findingId + t.timestamp + t.summary}>
                <td className="mono nowrap">{formatDateTime(t.timestamp)}</td>
                <td className="mono">{t.findingId}</td>
                <td>
                  <LevelBadge level={t.level} />
                </td>
                <td className="nowrap">{phaseShort(t.killChainPhase)}</td>
                <td>{t.summary}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}

function ActionPlan({ report }: { report: LogAuditReport }) {
  return (
    <>
      <p className="muted">
        Plano 5W2H gerado automaticamente. O prazo vem do nível de risco: crítico 24 h, alto 7 dias, médio 30 dias, baixo 90 dias.
      </p>
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>ID</th>
              <th>Prioridade</th>
              <th>O quê</th>
              <th>Por quê</th>
              <th>Quem</th>
              <th>Onde</th>
              <th>Quando</th>
              <th>Como</th>
              <th>Quanto</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            {report.actionPlan.map((a) => (
              <tr key={a.id}>
                <td className="mono nowrap">
                  {a.id}
                  <div className="faint">{a.findingId}</div>
                </td>
                <td>
                  <LevelBadge level={a.priority} />
                </td>
                <td style={{ minWidth: 220 }}>{a.what}</td>
                <td style={{ minWidth: 200 }} className="muted">
                  {a.why}
                </td>
                <td style={{ minWidth: 140 }}>{a.who}</td>
                <td className="mono small" style={{ minWidth: 140 }}>
                  {a.where}
                </td>
                <td className="nowrap">{formatDate(`${a.when}T12:00:00Z`)}</td>
                <td style={{ minWidth: 260 }} className="small">
                  {a.how}
                </td>
                <td className="nowrap">{a.howMuch}</td>
                <td>
                  <span className="chip">{a.status}</span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}

function People({ report }: { report: LogAuditReport }) {
  const users = useMemo(
    () => [...report.userActivity].sort((a, b) => b.findingCount - a.findingCount || b.failedLogins - a.failedLogins),
    [report],
  );
  return (
    <>
      <p className="muted">Atividade por pessoa: logins, falhas, acessos fora do horário, IPs, MACs e locais de onde cada conta se conectou.</p>
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Usuário</th>
              <th>ID</th>
              <th className="num">Sucessos</th>
              <th className="num">Falhas</th>
              <th className="num">Fora do horário</th>
              <th>IPs</th>
              <th>MACs</th>
              <th>Locais</th>
              <th>Primeiro / último</th>
              <th className="num">Achados</th>
            </tr>
          </thead>
          <tbody>
            {users.map((u) => (
              <tr key={u.userName}>
                <td className="nowrap">
                  <strong>{u.userName}</strong>
                </td>
                <td className="mono">{u.userId ?? '—'}</td>
                <td className="num">{u.successfulLogins}</td>
                <td className="num" style={{ color: u.failedLogins >= 5 ? 'var(--status-serious)' : undefined }}>
                  {u.failedLogins}
                </td>
                <td className="num">{u.offHoursLogins}</td>
                <td className="mono small">{u.sourceIps.join(', ')}</td>
                <td className="mono small">{u.macAddresses.join(', ')}</td>
                <td className="small">{u.locations.join('; ')}</td>
                <td className="mono small nowrap">
                  {formatShortTime(u.firstSeen)} / {formatShortTime(u.lastSeen)}
                </td>
                <td className="num">{u.findingCount > 0 ? <strong style={{ color: 'var(--status-serious)' }}>{u.findingCount}</strong> : 0}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}

function Network({ report }: { report: LogAuditReport }) {
  const n = report.networkSummary;
  const total = n.allowedConnections + n.deniedConnections;
  return (
    <div className="grid grid-2">
      <div className="card">
        <h3>Conexões no firewall</h3>
        <BarList
          data={[
            { key: 'Permitidas', value: n.allowedConnections },
            { key: 'Negadas', value: n.deniedConnections },
          ]}
          format={(v) => `${v} (${((v / total) * 100).toLocaleString('pt-BR', { maximumFractionDigits: 1 })}%)`}
        />
      </div>
      <div className="card">
        <h3>Eventos por VLAN</h3>
        <BarList data={n.vlans} />
      </div>
      <div className="card">
        <h3>Portas de destino mais usadas</h3>
        <BarList data={n.topDestinationPorts.map((p) => ({ key: `TCP/UDP ${p.key}`, value: p.value }))} />
      </div>
      <div className="card">
        <h3>Origens mais bloqueadas</h3>
        <BarList data={n.topDeniedSources} />
      </div>
      <div className="card" style={{ gridColumn: '1 / -1' }}>
        <h3>Volume enviado por origem</h3>
        <p className="small faint">
          Um único servidor concentra quase todo o volume de saída do dia: é o sinal que dispara o detector de exfiltração (LA-013).
        </p>
        <BarList data={n.topOutboundBytesBySource} format={formatBytes} />
      </div>
      <p className="small faint" style={{ gridColumn: '1 / -1' }}>
        Topologia, VLANs e fluxos permitidos estão na{' '}
        <a href={blob('docs/grc/network-architecture.md')} target="_blank" rel="noreferrer">
          arquitetura de rede de referência
        </a>
        .
      </p>
    </div>
  );
}
