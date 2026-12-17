import { useEffect, useId, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import {
  AlertStatusPill,
  CopyText,
  Drawer,
  EmptyState,
  ErrorState,
  Feedback,
  LoadingBlock,
  PageHead,
  RequireCapability,
  RiskFactors,
  SeverityBadge,
} from '../components/soc';
import type { ApiError } from '../lib/api/client';
import type { AlertResponse, AlertStatus, Severity } from '../lib/api/types';
import { ALERT_STATUSES, SEVERITIES } from '../lib/api/types';
import { formatDateTime, LEVELS } from '../lib/format';
import { useGateway, type DataGateway } from '../lib/gateway';
import { effectiveUsername, useSession } from '../lib/session';
import { ALERT_STATUS_META, shortId } from '../lib/socFormat';
import { alertRequiresReason, isAlertActive, isAlertPromotable } from '../lib/socModel';
import { timeAgo } from '../lib/threats';
import { toApiError, useResource } from '../lib/useResource';
import { Icon } from '../components/Icon';

export default function AlertsPage() {
  return (
    <>
      <PageHead
        eyebrow="Centro de alertas"
        title="Alertas"
        lead="Cada alerta traz a regra, a técnica MITRE, as evidências e os fatores que somaram a pontuação de risco. As ações seguem a máquina de estados do backend."
      />
      <div className="container soc-page">
        <RequireCapability capability="soc.alerts" what="O centro de alertas">
          <AlertCenter />
        </RequireCapability>
      </div>
    </>
  );
}

function AlertCenter() {
  const gateway = useGateway();
  const navigate = useNavigate();
  const [params, setParams] = useSearchParams();
  const [status, setStatus] = useState<AlertStatus | ''>('');
  const [severity, setSeverity] = useState<Severity | ''>('');
  const [selected, setSelected] = useState<string[]>([]);
  const [title, setTitle] = useState('');
  const [promoting, setPromoting] = useState(false);
  const [promoteError, setPromoteError] = useState<ApiError | null>(null);
  const titleId = useId();
  const openId = params.get('alerta');

  const list = useResource(() => gateway.alerts({ status: status || undefined, severity: severity || undefined, limit: 200 }), [gateway, status, severity], {
    pollMs: gateway.mode === 'LIVE' ? 15_000 : 10_000,
  });
  const alerts = list.data ?? [];

  // A selecao so guarda alertas ainda promoviveis (o estado pode mudar a cada atualizacao).
  useEffect(() => {
    if (!list.data) return;
    // oxlint-disable-next-line react/set-state-in-effect -- a selecao descarta alertas que deixaram de ser promoviveis apos a atualizacao
    setSelected((prev) => prev.filter((id) => list.data!.some((a) => a.alertId === id && isAlertPromotable(a.status))));
  }, [list.data]);

  const open = (alertId: string | null) => {
    const next = new URLSearchParams(params);
    if (alertId) next.set('alerta', alertId);
    else next.delete('alerta');
    setParams(next, { replace: !alertId });
  };

  async function promote(ids: string[]) {
    setPromoting(true);
    setPromoteError(null);
    try {
      const incident = await gateway.createIncident({ alertIds: ids, title: title.trim() || undefined });
      navigate(`/soc/incidentes/${incident.incidentId}`);
    } catch (error) {
      setPromoteError(toApiError(error));
      setPromoting(false);
    }
  }

  const toggle = (id: string) => setSelected((prev) => (prev.includes(id) ? prev.filter((x) => x !== id) : [...prev, id]));

  return (
    <div className="grid" style={{ gap: '1.25rem' }}>
      <div className="filters">
        <div className="segmented" role="group" aria-label="Filtrar por status">
          <button type="button" aria-pressed={status === ''} onClick={() => setStatus('')}>
            Todos
          </button>
          {ALERT_STATUSES.map((s) => (
            <button key={s} type="button" aria-pressed={status === s} onClick={() => setStatus(s)}>
              <Icon name={ALERT_STATUS_META[s].icon} />
              {ALERT_STATUS_META[s].label}
            </button>
          ))}
        </div>
        <label className="field filter-select">
          <span className="sr-only">Severidade</span>
          <select className="select" value={severity} onChange={(e) => setSeverity(e.target.value as Severity | '')} aria-label="Filtrar por severidade">
            <option value="">Todas as severidades</option>
            {SEVERITIES.map((s) => (
              <option key={s} value={s}>
                {LEVELS[s].label}
              </option>
            ))}
          </select>
        </label>
        <span className="refresh-meta" aria-live="polite">
          {list.refreshing && <span className="spinner" aria-hidden="true" />}
          {list.data ? `${alerts.length} alerta${alerts.length === 1 ? '' : 's'}` : ''}
        </span>
      </div>

      {selected.length > 0 && (
        <div className="selection-bar" role="region" aria-label="Promover alertas selecionados">
          <strong>
            {selected.length} alerta{selected.length === 1 ? '' : 's'} selecionado{selected.length === 1 ? '' : 's'}
          </strong>
          <label htmlFor={titleId} className="sr-only">
            Título do incidente (opcional)
          </label>
          <input
            id={titleId}
            className="input"
            placeholder="Título do incidente (opcional: usa a regra mais severa)"
            value={title}
            maxLength={200}
            onChange={(e) => setTitle(e.target.value)}
          />
          <button type="button" className="btn btn-primary btn-sm" disabled={promoting} onClick={() => void promote(selected)}>
            {promoting ? 'Promovendo…' : <>Promover a incidente <Icon name="arrow-right" /></>}
          </button>
          <button type="button" className="btn btn-ghost btn-sm" onClick={() => setSelected([])}>
            Limpar
          </button>
          {promoteError && <ErrorState compact error={promoteError} />}
        </div>
      )}

      {list.status === 'loading' ? (
        <div className="card">
          <LoadingBlock lines={8} />
        </div>
      ) : list.status === 'error' && !list.data ? (
        <ErrorState error={list.error} onRetry={list.reload} />
      ) : alerts.length === 0 ? (
        <div className="card">
          <EmptyState icon="circle-check" title="Nenhum alerta com esses filtros.">
            Rode um cenário no <Link to="/laboratorio">laboratório</Link> para ver alertas chegando.
          </EmptyState>
        </div>
      ) : (
        <div className="table-wrap">
          <table className="alerts-table">
            <thead>
              <tr>
                <th>
                  <span className="sr-only">Selecionar</span>
                </th>
                <th>Severidade</th>
                <th>Alerta</th>
                <th>MITRE ATT&CK</th>
                <th>Status</th>
                <th className="num">Risco</th>
                <th>Criado</th>
              </tr>
            </thead>
            <tbody>
              {alerts.map((a) => {
                const promotable = isAlertPromotable(a.status);
                return (
                  <tr key={a.alertId} className={`row-link${selected.includes(a.alertId) ? ' is-selected' : ''}`} onClick={() => open(a.alertId)}>
                    <td onClick={(e) => e.stopPropagation()}>
                      <input
                        type="checkbox"
                        checked={selected.includes(a.alertId)}
                        disabled={!promotable}
                        onChange={() => toggle(a.alertId)}
                        aria-label={promotable ? `Selecionar ${a.ruleName} para promover` : `${a.ruleName}: só alertas reconhecidos ou em triagem podem ser promovidos`}
                        title={promotable ? 'Selecionar para promover a incidente' : 'Só alertas reconhecidos ou em triagem podem ser promovidos'}
                      />
                    </td>
                    <td>
                      <SeverityBadge severity={a.severity} />
                    </td>
                    <td className="cell-title">
                      <button type="button" className="link-btn" onClick={(e) => (e.stopPropagation(), open(a.alertId))}>
                        {a.ruleName}
                      </button>
                      <div className="small faint mono">
                        {a.ruleId} · {a.actorUserId}
                      </div>
                    </td>
                    <td className="small">
                      <span className="mono">{a.mitreTechnique.split(' - ')[0]}</span>
                      <div className="faint">{a.mitreTactic}</div>
                    </td>
                    <td>
                      <AlertStatusPill status={a.status} />
                    </td>
                    <td className="num">
                      <span className={`prio prio-${a.priority}`}>{a.priority}</span> {a.riskScore}
                    </td>
                    <td className="nowrap small muted" title={formatDateTime(a.createdAt)}>
                      {timeAgo(a.createdAt)}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}

      <Drawer open={openId !== null} onClose={() => open(null)} title={<span className="eyebrow" style={{ margin: 0 }}>Alerta {openId ? shortId(openId) : ''}</span>}>
        {openId && <AlertDetail key={openId} gateway={gateway} alertId={openId} onChanged={() => void list.reload()} onPromote={(id) => void promote([id])} />}
      </Drawer>
    </div>
  );
}

function AlertDetail({ gateway, alertId, onChanged, onPromote }: { gateway: DataGateway; alertId: string; onChanged: () => void; onPromote: (id: string) => void }) {
  const session = useSession();
  const detail = useResource(() => gateway.alert(alertId), [gateway, alertId]);
  const [target, setTarget] = useState<AlertStatus | null>(null);
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const reasonId = useId();

  if (detail.status === 'loading') return <LoadingBlock lines={10} />;
  if (!detail.data) return <ErrorState error={detail.error!} onRetry={detail.reload} />;
  const alert: AlertResponse = detail.data;
  const needsReason = target ? alertRequiresReason(alert.status, target) : false;
  const me = effectiveUsername(session);

  async function act(run: () => Promise<AlertResponse>, done: string) {
    setBusy(true);
    setError(null);
    try {
      const updated = await run();
      detail.setData(updated);
      setTarget(null);
      setReason('');
      setFeedback(done);
      onChanged();
    } catch (err) {
      setError(toApiError(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <>
      <div className="detail-head">
        <div className="chips">
          <SeverityBadge severity={alert.severity} />
          <AlertStatusPill status={alert.status} />
          <span className={`prio prio-${alert.priority}`}>{alert.priority}</span>
        </div>
        <h2 className="detail-title">{alert.ruleName}</h2>
        <p className="small muted" style={{ margin: 0 }}>
          {alert.ruleId} · ator <span className="mono">{alert.actorUserId}</span> · detectado {formatDateTime(alert.detectedAt)}
        </p>
      </div>

      <section className="detail-section" aria-label="Ações">
        <h3>Ações</h3>
        {alert.allowedTransitions.length === 0 && !isAlertPromotable(alert.status) ? (
          <p className="small muted" style={{ margin: 0 }}>
            {alert.status === 'ESCALATED'
              ? 'Alerta escalado: ele sai deste estado apenas quando o incidente for encerrado.'
              : 'Nenhuma transição manual disponível neste estado.'}
          </p>
        ) : (
          <div className="action-row">
            {alert.allowedTransitions.map((t) => (
              <button
                key={t}
                type="button"
                className={`btn btn-sm ${target === t ? 'btn-primary' : 'btn-ghost'}`}
                disabled={busy}
                aria-pressed={target === t}
                onClick={() => {
                  setError(null);
                  if (alertRequiresReason(alert.status, t)) setTarget(target === t ? null : t);
                  else void act(() => gateway.transitionAlert(alert.alertId, t), `Alerta movido para ${ALERT_STATUS_META[t].label.toLowerCase()}.`);
                }}
              >
                <Icon name={ALERT_STATUS_META[t].icon} /> {ALERT_STATUS_META[t].verb}
              </button>
            ))}
            {isAlertPromotable(alert.status) && (
              <button type="button" className="btn btn-sm btn-ghost" disabled={busy} onClick={() => onPromote(alert.alertId)}>
                <Icon name="chevrons-up" /> Promover a incidente
              </button>
            )}
            {isAlertActive(alert.status) && alert.assignee !== me && (
              <button type="button" className="btn btn-sm btn-ghost" disabled={busy} onClick={() => void act(() => gateway.assignAlert(alert.alertId, me), 'Alerta atribuído a você.')}>
                <Icon name="user" /> Assumir
              </button>
            )}
          </div>
        )}
        {target && needsReason && (
          <form
            className="reason-form"
            onSubmit={(e) => {
              e.preventDefault();
              if (reason.trim()) void act(() => gateway.transitionAlert(alert.alertId, target, reason.trim()), `Alerta movido para ${ALERT_STATUS_META[target].label.toLowerCase()}.`);
            }}
          >
            <label className="field" htmlFor={reasonId}>
              <span>Justificativa para {ALERT_STATUS_META[target].verb.toLowerCase()} (obrigatória)</span>
              <textarea id={reasonId} className="textarea" value={reason} maxLength={1000} onChange={(e) => setReason(e.target.value)} required autoFocus />
            </label>
            <div className="action-row">
              <button type="submit" className="btn btn-primary btn-sm" disabled={busy || !reason.trim()}>
                Confirmar
              </button>
              <button type="button" className="btn btn-ghost btn-sm" onClick={() => setTarget(null)}>
                Cancelar
              </button>
              <span className="counter">{reason.length}/1000</span>
            </div>
          </form>
        )}
        <Feedback message={feedback} />
        {error && <ErrorState compact error={error} />}
        {alert.incidentId && (
          <Link className="btn btn-ghost btn-sm" to={`/soc/incidentes/${alert.incidentId}`}>
            Abrir incidente {shortId(alert.incidentId)} <Icon name="arrow-right" />
          </Link>
        )}
      </section>

      <section className="detail-section">
        <h3>Por que este risco?</h3>
        <RiskFactors factors={alert.riskFactors} score={alert.riskScore} />
      </section>

      <section className="detail-section">
        <h3>Contexto</h3>
        <dl className="kv">
          <dt>MITRE</dt>
          <dd>
            {alert.mitreTactic} · <span className="mono">{alert.mitreTechnique}</span>
          </dd>
          <dt>Playbook</dt>
          <dd className="mono">{alert.recommendedPlaybookId ?? '—'}</dd>
          <dt>Responsável</dt>
          <dd className="mono">{alert.assignee ?? '—'}</dd>
          <dt>Correlation id</dt>
          <dd>
            <CopyText value={alert.correlationId} />
          </dd>
          <dt>Criado</dt>
          <dd>{formatDateTime(alert.createdAt)}</dd>
          {alert.acknowledgedAt && (
            <>
              <dt>Reconhecido</dt>
              <dd>{formatDateTime(alert.acknowledgedAt)}</dd>
            </>
          )}
        </dl>
      </section>

      <section className="detail-section">
        <h3>Evidências ({alert.evidenceEventIds.length})</h3>
        {alert.evidenceEventIds.length === 0 ? (
          <p className="small muted">Sem eventos vinculados.</p>
        ) : (
          <ul className="evidence-list">
            {alert.evidenceEventIds.map((id) => (
              <li key={id}>
                <span aria-hidden="true">⊞</span> <CopyText value={id} />
              </li>
            ))}
          </ul>
        )}
      </section>

      <section className="detail-section">
        <h3>Histórico</h3>
        {alert.history.length === 0 ? (
          <p className="small muted">Ainda sem transições: o alerta aguarda reconhecimento.</p>
        ) : (
          <ol className="history">
            {alert.history.map((h, i) => (
              <li key={i}>
                <span className="small">
                  <strong>{ALERT_STATUS_META[h.fromStatus].label}</strong> → <strong>{ALERT_STATUS_META[h.toStatus].label}</strong>
                </span>
                <span className="small faint">
                  {formatDateTime(h.at)} · <span className="mono">{h.actor}</span>
                </span>
                {h.reason && <span className="small muted">“{h.reason}”</span>}
              </li>
            ))}
          </ol>
        )}
      </section>
    </>
  );
}
