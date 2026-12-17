import { useState, type CSSProperties, type ReactNode } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { BarList } from '../components/charts';
import {
  AlertStatusPill,
  EmptyState,
  ErrorState,
  IncidentStatusPill,
  LoadingBlock,
  PageHead,
  RequireCapability,
  SeverityBadge,
  Skeleton,
} from '../components/soc';
import { useTooltip } from '../components/useTooltip';
import type { AlertResponse, IncidentResponse, Severity, SocMetricsResponse, TimeMetricResponse } from '../lib/api/types';
import { ALERT_STATUSES, SEVERITIES } from '../lib/api/types';
import { formatDateTime, formatShortTime, LEVELS } from '../lib/format';
import { useGateway } from '../lib/gateway';
import { timeAgo } from '../lib/threats';
import { effectiveRole, useSession } from '../lib/session';
import { ALERT_STATUS_META, formatDuration, scoreHistogram, shortId, topCounts } from '../lib/socFormat';
import { can, isAlertActive, isIncidentOpen } from '../lib/socModel';
import { useResource } from '../lib/useResource';
import { Icon } from '../components/Icon';

export default function SocDashboardPage() {
  return (
    <>
      <PageHead
        eyebrow="Centro de operações"
        title="Painel do SOC"
        lead="Alertas ativos, incidentes em tratamento e os tempos de detecção, reconhecimento e resposta, calculados com as mesmas definições da API."
      />
      <div className="container soc-page">
        <RequireCapability capability="soc.metrics" what="O painel do SOC">
          <Dashboard />
        </RequireCapability>
      </div>
    </>
  );
}

interface DashboardData {
  metrics: SocMetricsResponse;
  alerts: AlertResponse[] | null;
  incidents: IncidentResponse[] | null;
}

function Dashboard() {
  const gateway = useGateway();
  const session = useSession();
  const operator = can(effectiveRole(session), 'soc.alerts');
  const data = useResource<DashboardData>(
    async () => {
      const [metrics, alerts, incidents] = await Promise.all([
        gateway.metrics(),
        operator ? gateway.alerts({ limit: 500 }) : Promise.resolve(null),
        operator ? gateway.incidents({ limit: 100 }) : Promise.resolve(null),
      ]);
      return { metrics, alerts, incidents };
    },
    [gateway, operator],
    { pollMs: gateway.mode === 'LIVE' ? 15_000 : 10_000 },
  );

  if (data.status === 'loading') {
    return (
      <div className="grid" style={{ gap: '1.25rem' }}>
        <div className="kpis">
          {Array.from({ length: 5 }, (_, i) => (
            <div className="kpi" key={i}>
              <Skeleton lines={2} height={18} />
            </div>
          ))}
        </div>
        <div className="grid grid-2">
          <div className="card">
            <LoadingBlock lines={5} />
          </div>
          <div className="card">
            <LoadingBlock lines={5} />
          </div>
        </div>
      </div>
    );
  }
  if (!data.data) return <ErrorState error={data.error!} onRetry={data.reload} />;

  const { metrics, alerts, incidents } = data.data;
  return (
    <div className="grid" style={{ gap: '1.5rem' }}>
      <div className="dash-toolbar">
        <span className="refresh-meta" aria-live="polite">
          {data.refreshing ? <span className="spinner" aria-hidden="true" /> : <span className="mode-dot live" aria-hidden="true" />}
          Atualizado às {formatShortTime(metrics.generatedAt)} · atualização automática a cada {gateway.mode === 'LIVE' ? '15' : '10'} s
        </span>
        <button type="button" className="btn btn-ghost btn-sm" onClick={() => void data.reload()} disabled={data.refreshing}>
          <Icon name="rotate-ccw" /> Atualizar
        </button>
      </div>
      {data.status === 'error' && <ErrorState compact error={data.error} onRetry={data.reload} />}

      <Kpis metrics={metrics} />

      <div className="grid grid-2">
        <ChartCard
          title="Alertas ativos por severidade"
          note="Novos, reconhecidos e em triagem."
          chart={<SeverityBreakdown counts={metrics.activeAlertsBySeverity} total={metrics.activeAlerts} />}
          table={
            <SimpleTable
              head={['Severidade', 'Alertas ativos']}
              rows={SEVERITIES.map((s) => [<SeverityBadge key={s} severity={s} />, metrics.activeAlertsBySeverity[s] ?? 0])}
            />
          }
        />
        <ChartCard
          title="Todos os alertas por status"
          note="Inclui escalados e encerrados."
          chart={
            <BarList
              data={ALERT_STATUSES.map((s) => ({ key: ALERT_STATUS_META[s].label, value: metrics.alertsByStatus[s] ?? 0 }))}
            />
          }
          table={<SimpleTable head={['Status', 'Alertas']} rows={ALERT_STATUSES.map((s) => [ALERT_STATUS_META[s].label, metrics.alertsByStatus[s] ?? 0])} />}
        />
      </div>

      {alerts && incidents ? (
        <>
          <div className="grid dash-main">
            <RecentAlerts alerts={alerts} />
            <OpenIncidents incidents={incidents} />
          </div>
          <div className="grid grid-3">
            <ChartCard
              title="Regras mais acionadas"
              chart={<TopList data={topRules(alerts, 6)} empty="Nenhum alerta ainda." />}
              table={<SimpleTable head={['Regra', 'Alertas']} rows={topCounts(alerts, (a) => `${a.ruleId} · ${a.ruleName}`, 15).map((r) => [r.key, r.value])} />}
            />
            <ChartCard
              title="Táticas MITRE ATT&CK"
              chart={<TopList data={topCounts(alerts, (a) => a.mitreTactic, 6)} empty="Nenhum alerta ainda." />}
              table={<SimpleTable head={['Tática', 'Alertas']} rows={topCounts(alerts, (a) => a.mitreTactic, 15).map((r) => [r.key, r.value])} />}
            />
            <ChartCard
              title="Distribuição da pontuação de risco"
              note="Faixas de 10 pontos; prioridade P1 a partir de 80."
              chart={<Histogram scores={alerts.map((a) => a.riskScore)} />}
              table={
                <SimpleTable
                  head={['Faixa', 'Alertas']}
                  rows={scoreHistogram(alerts.map((a) => a.riskScore)).map((b) => [`${b.from}–${b.to}`, b.count])}
                />
              }
            />
          </div>
        </>
      ) : (
        <div className="callout small">
          <strong>Somente leitura.</strong> O perfil de auditoria vê as métricas do SOC, mas não a lista de alertas e incidentes,
          restrita a analistas e à gerência do SOC.
        </div>
      )}
    </div>
  );
}

function Kpis({ metrics }: { metrics: SocMetricsResponse }) {
  const time = (label: string, metric: TimeMetricResponse, help: string) => (
    <div className="kpi" title={help}>
      <span className="kpi-label">{label}</span>
      <span className="kpi-value">{metric.sampleSize > 0 && metric.medianSeconds === 0 ? '< 1 s' : formatDuration(metric.medianSeconds)}</span>
      <span className="kpi-sub">
        mediana · média {formatDuration(metric.averageSeconds)} · n = {metric.sampleSize}
      </span>
    </div>
  );
  const critical = metrics.criticalOpenIncidents;
  return (
    <section className="kpis" aria-label="Indicadores do SOC">
      <div className="kpi">
        <span className="kpi-label">Alertas ativos</span>
        <span className="kpi-value">{metrics.activeAlerts}</span>
        <span className="kpi-sub">
          {metrics.activeAlertsByStatus.NEW ?? 0} novos · {metrics.activeAlertsByStatus.ACKNOWLEDGED ?? 0} reconhecidos ·{' '}
          {metrics.activeAlertsByStatus.IN_TRIAGE ?? 0} em triagem
        </span>
      </div>
      <div className="kpi">
        <span className="kpi-label">Incidentes abertos</span>
        <span className="kpi-value">{metrics.openIncidents}</span>
        <span className="kpi-flag">
          {critical > 0 ? (
            <>
              <span style={{ color: LEVELS.CRITICAL.color }} aria-hidden="true">
                <Icon name={LEVELS.CRITICAL.icon} />
              </span>
              {critical} crítico{critical === 1 ? '' : 's'} em aberto
            </>
          ) : (
            <>
              <span style={{ color: 'var(--status-good)' }} aria-hidden="true">
                <Icon name="circle-check" />
              </span>
              nenhum crítico em aberto
            </>
          )}
        </span>
      </div>
      {time('MTTD', metrics.mttd, 'Detecção → alerta disponível no SOC')}
      {time('MTTA', metrics.mtta, 'Alerta criado → primeiro reconhecimento')}
      {time('MTTR', metrics.mttr, 'Incidente aberto → encerrado')}
    </section>
  );
}

/** Cartao de grafico com alternativa em tabela (acessibilidade e leitura exata). */
function ChartCard({ title, note, chart, table }: { title: string; note?: string; chart: ReactNode; table: ReactNode }) {
  const [view, setView] = useState<'chart' | 'table'>('chart');
  return (
    <section className="card">
      <div className="panel-title">
        <div>
          <h2>{title}</h2>
          {note && <span className="small faint">{note}</span>}
        </div>
        <div className="view-toggle" role="group" aria-label={`Visualização: ${title}`}>
          <button type="button" aria-pressed={view === 'chart'} onClick={() => setView('chart')}>
            Gráfico
          </button>
          <button type="button" aria-pressed={view === 'table'} onClick={() => setView('table')}>
            Tabela
          </button>
        </div>
      </div>
      {view === 'chart' ? chart : table}
    </section>
  );
}

function SimpleTable({ head, rows }: { head: string[]; rows: ReactNode[][] }) {
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            {head.map((h, i) => (
              <th key={h} className={i === head.length - 1 ? 'num' : undefined}>
                {h}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row, r) => (
            <tr key={r}>
              {row.map((cell, c) => (
                <td key={c} className={c === row.length - 1 ? 'num' : undefined}>
                  {cell}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function SeverityBreakdown({ counts, total }: { counts: Record<string, number>; total: number }) {
  const tip = useTooltip();
  if (total === 0) return <EmptyState icon="circle-check" title="Nenhum alerta ativo." />;
  const order: Severity[] = ['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'];
  return (
    <div className="dist">
      <div className="dist-bar" role="img" aria-label={order.map((s) => `${LEVELS[s].label}: ${counts[s] ?? 0}`).join(', ')}>
        {order
          .filter((s) => (counts[s] ?? 0) > 0)
          .map((s) => (
            <span
              key={s}
              style={{ width: `${((counts[s] ?? 0) / total) * 100}%`, background: LEVELS[s].color }}
              onMouseMove={(e) =>
                tip.show(
                  e,
                  <>
                    <strong>
                      <Icon name={LEVELS[s].icon} /> {LEVELS[s].label}
                    </strong>
                    {counts[s]} de {total} alertas ativos
                  </>,
                )
              }
              onMouseLeave={tip.hide}
            />
          ))}
      </div>
      <div className="legend">
        {order.map((s) => (
          <span key={s}>
            <span style={{ color: LEVELS[s].color }} aria-hidden="true">
              <Icon name={LEVELS[s].icon} />
            </span>
            {LEVELS[s].label} <strong>{counts[s] ?? 0}</strong>
          </span>
        ))}
      </div>
      {tip.node}
    </div>
  );
}

/** Regras por quantidade de alertas: rotulo curto (id) e o nome da regra no tooltip. */
function topRules(alerts: AlertResponse[], limit: number) {
  const names = new Map(alerts.map((a) => [a.ruleId, a.ruleName]));
  return topCounts(alerts, (a) => a.ruleId, limit).map((r) => ({ ...r, note: names.get(r.key) }));
}

function TopList({ data, empty }: { data: { key: string; value: number; note?: string }[]; empty: string }) {
  if (data.length === 0) return <EmptyState title={empty} />;
  return <BarList data={data} />;
}

function Histogram({ scores }: { scores: number[] }) {
  const tip = useTooltip();
  const bins = scoreHistogram(scores);
  const max = Math.max(...bins.map((b) => b.count), 1);
  if (scores.length === 0) return <EmptyState title="Nenhum alerta ainda." />;
  return (
    <figure style={{ margin: 0 }}>
      <div className="histogram" role="img" aria-label={`Histograma de ${scores.length} pontuações de risco em faixas de 10 pontos`}>
        {bins.map((b) => (
          <div
            key={b.from}
            className={`hbar${b.count === 0 ? ' zero' : ''}`}
            onMouseMove={(e) =>
              tip.show(
                e,
                <>
                  <strong>
                    Risco {b.from}–{b.to}
                  </strong>
                  {b.count} alerta{b.count === 1 ? '' : 's'}
                </>,
              )
            }
            onMouseLeave={tip.hide}
          >
            <span style={{ height: `${(b.count / max) * 100}%` } as CSSProperties} />
          </div>
        ))}
      </div>
      <div className="histogram-axis" aria-hidden="true">
        {bins.map((b) => (
          <span key={b.from}>{b.from}</span>
        ))}
      </div>
      <figcaption className="small faint" style={{ marginTop: '0.4rem' }}>
        Pontuação de 0 a 100 · P4 abaixo de 40 · P3 de 40 a 59 · P2 de 60 a 79 · P1 a partir de 80
      </figcaption>
      {tip.node}
    </figure>
  );
}

function RecentAlerts({ alerts }: { alerts: AlertResponse[] }) {
  const navigate = useNavigate();
  const recent = alerts.slice(0, 8);
  return (
    <section className="card">
      <div className="panel-title">
        <h2>Alertas recentes</h2>
        <Link className="link-more" to="/soc/alertas">
          Todos os alertas <Icon name="arrow-right" />
        </Link>
      </div>
      {recent.length === 0 ? (
        <EmptyState title="Nenhum alerta.">Rode um cenário no laboratório para gerar alertas.</EmptyState>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Severidade</th>
                <th>Regra</th>
                <th>Status</th>
                <th className="num">Risco</th>
                <th>Criado</th>
              </tr>
            </thead>
            <tbody>
              {recent.map((a) => (
                <tr
                  key={a.alertId}
                  className="row-link"
                  tabIndex={0}
                  onClick={() => navigate(`/soc/alertas?alerta=${a.alertId}`)}
                  onKeyDown={(e) => e.key === 'Enter' && navigate(`/soc/alertas?alerta=${a.alertId}`)}
                  aria-label={`Abrir alerta ${a.ruleName}`}
                >
                  <td>
                    <SeverityBadge severity={a.severity} />
                  </td>
                  <td className="cell-title">
                    <strong>{a.ruleName}</strong>
                    <div className="small faint mono">
                      {a.ruleId} · {a.actorUserId}
                    </div>
                  </td>
                  <td>
                    <AlertStatusPill status={a.status} />
                  </td>
                  <td className="num">{a.riskScore}</td>
                  <td className="nowrap small muted" title={formatDateTime(a.createdAt)}>
                    {timeAgo(a.createdAt)}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <p className="small faint" style={{ margin: '0.75rem 0 0' }}>
        {alerts.filter((a) => isAlertActive(a.status)).length} ativos de {alerts.length} no total.
      </p>
    </section>
  );
}

function OpenIncidents({ incidents }: { incidents: IncidentResponse[] }) {
  const open = incidents.filter((i) => isIncidentOpen(i.status));
  return (
    <section className="card">
      <div className="panel-title">
        <h2>Incidentes em aberto</h2>
        <Link className="link-more" to="/soc/incidentes">
          Todos <Icon name="arrow-right" />
        </Link>
      </div>
      {open.length === 0 ? (
        <EmptyState icon="circle-check" title="Nenhum incidente em aberto." />
      ) : (
        <ul className="incident-mini">
          {open.map((i) => (
            <li key={i.incidentId}>
              <Link to={`/soc/incidentes/${i.incidentId}`}>
                <span className="incident-mini-top">
                  <SeverityBadge severity={i.severity} />
                  <IncidentStatusPill status={i.status} />
                </span>
                <strong>{i.title}</strong>
                <span className="small faint">
                  {shortId(i.incidentId)} · {i.alertIds.length} alerta{i.alertIds.length === 1 ? '' : 's'} · aberto {timeAgo(i.createdAt)}
                </span>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
