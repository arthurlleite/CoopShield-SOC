import { useId, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  AlertStatusPill,
  CopyText,
  EmptyState,
  ErrorState,
  Feedback,
  IncidentStatusPill,
  LoadingBlock,
  RequireCapability,
  SeverityBadge,
  SourceNote,
} from '../components/soc';
import type { ApiError } from '../lib/api/client';
import type { AlertResponse, IncidentClassification, IncidentPlaybookRecommendation, IncidentResponse, IncidentStatus } from '../lib/api/types';
import { formatDateTime } from '../lib/format';
import { useGateway, type DataGateway } from '../lib/gateway';
import { effectiveRole, useSession } from '../lib/session';
import {
  ACTION_TYPE_LABEL,
  CLASSIFICATION_LABEL,
  INCIDENT_STATUS_META,
  PHASE_LABEL,
  ROLE_LABEL,
  shortId,
  TIMELINE_LABEL,
} from '../lib/socFormat';
import { acceptsResponseActions, canCloseIncident, closingClassifications, groupStepsByPhase } from '../lib/socModel';
import { toApiError, useResource } from '../lib/useResource';
import { Icon } from '../components/Icon';

const LIFECYCLE: IncidentStatus[] = ['OPEN', 'INVESTIGATING', 'CONTAINED', 'ERADICATED', 'RECOVERED', 'CLOSED'];

interface Workspace {
  incident: IncidentResponse;
  recommendations: IncidentPlaybookRecommendation[];
  alerts: (AlertResponse | null)[];
}

export default function IncidentPage() {
  return (
    <div className="container soc-page incident-page">
      <RequireCapability capability="soc.incidents" what="A investigação de incidentes">
        <IncidentWorkspace />
      </RequireCapability>
    </div>
  );
}

async function loadWorkspace(gateway: DataGateway, id: string): Promise<Workspace> {
  const [incident, recommendations] = await Promise.all([gateway.incident(id), gateway.recommendations(id)]);
  const alerts = await Promise.all(incident.alertIds.map((alertId) => gateway.alert(alertId).catch(() => null)));
  return { incident, recommendations, alerts };
}

function IncidentWorkspace() {
  const { id = '' } = useParams();
  const gateway = useGateway();
  const ws = useResource(() => loadWorkspace(gateway, id), [gateway, id]);
  const [feedback, setFeedback] = useState<string | null>(null);

  if (ws.status === 'loading') {
    return (
      <div className="card" style={{ marginTop: '3rem' }}>
        <LoadingBlock lines={10} label="Carregando incidente…" />
      </div>
    );
  }
  if (!ws.data) {
    return (
      <div style={{ paddingTop: '3rem' }}>
        <Link to="/soc/incidentes" className="small">
          <Icon name="arrow-left" /> Incidentes
        </Link>
        <h1 style={{ fontSize: '2rem', marginTop: '1rem' }}>Incidente indisponível</h1>
        <ErrorState error={ws.error!} onRetry={ws.reload} />
      </div>
    );
  }

  const { incident, recommendations, alerts } = ws.data;
  /** Atualiza com a resposta da API e recarrega recomendacoes/alertas (que mudam com a acao). */
  const applied = (updated: IncidentResponse, message: string) => {
    ws.setData({ ...ws.data!, incident: updated });
    setFeedback(message);
    void ws.reload();
  };

  return (
    <>
      <header className="incident-head">
        <Link to="/soc/incidentes" className="small">
          <Icon name="arrow-left" /> Incidentes
        </Link>
        <div className="chips" style={{ marginTop: '1rem' }}>
          <SeverityBadge severity={incident.severity} />
          <IncidentStatusPill status={incident.status} />
          {incident.classification && <span className="chip">{CLASSIFICATION_LABEL[incident.classification]}</span>}
        </div>
        <h1>{incident.title}</h1>
        <p className="small muted incident-meta">
          <CopyText value={incident.incidentId} label={`#${shortId(incident.incidentId)}`} />
          <span>aberto por {incident.createdBy} em {formatDateTime(incident.createdAt)}</span>
          <span>{incident.assignee ? `responsável ${incident.assignee}` : 'sem responsável'}</span>
          <span>atualizado {formatDateTime(incident.updatedAt)}</span>
        </p>
        <SourceNote />
        <Lifecycle status={incident.status} />
      </header>

      <Feedback message={feedback} />

      <div className="incident-grid">
        <div className="grid" style={{ gap: '1.25rem', alignContent: 'start' }}>
          <StatusActions gateway={gateway} incident={incident} onApplied={applied} />
          <PlaybookPanel gateway={gateway} incident={incident} recommendations={recommendations} onApplied={applied} />
        </div>
        <div className="grid" style={{ gap: '1.25rem', alignContent: 'start' }}>
          <TimelinePanel gateway={gateway} incident={incident} onApplied={applied} />
          <LinkedAlerts incident={incident} alerts={alerts} />
          <EvidencePanel incident={incident} />
        </div>
      </div>
    </>
  );
}

function Lifecycle({ status }: { status: IncidentStatus }) {
  const index = LIFECYCLE.indexOf(status);
  return (
    <ol className="lifecycle" aria-label="Ciclo de vida do incidente (NIST SP 800-61)">
      {LIFECYCLE.map((s, i) => (
        <li key={s} className={i < index ? 'done' : i === index ? 'current' : ''} aria-current={i === index ? 'step' : undefined}>
          <span className="lc-dot" aria-hidden="true">
            <Icon name={i < index ? 'check' : INCIDENT_STATUS_META[s].icon} />
          </span>
          <span className="lc-label">{INCIDENT_STATUS_META[s].label}</span>
        </li>
      ))}
    </ol>
  );
}

type Applied = (incident: IncidentResponse, message: string) => void;

function StatusActions({ gateway, incident, onApplied }: { gateway: DataGateway; incident: IncidentResponse; onApplied: Applied }) {
  const session = useSession();
  const role = effectiveRole(session);
  const [closing, setClosing] = useState(false);
  const [classification, setClassification] = useState<IncidentClassification | ''>('');
  const [summary, setSummary] = useState('');
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);
  const ids = { cls: useId(), sum: useId(), reason: useId() };
  const allowedClasses = closingClassifications(incident.status);
  const canClose = canCloseIncident(role, incident.severity);

  async function move(target: IncidentStatus) {
    setBusy(true);
    setError(null);
    try {
      const updated = await gateway.transitionIncident(incident.incidentId, {
        targetStatus: target,
        reason: reason.trim() || undefined,
        ...(target === 'CLOSED' ? { classification: classification || undefined, resolutionSummary: summary.trim() } : {}),
      });
      setReason('');
      setClosing(false);
      onApplied(updated, `Incidente agora está ${INCIDENT_STATUS_META[target].label.toLowerCase()}.`);
    } catch (err) {
      setError(toApiError(err));
    } finally {
      setBusy(false);
    }
  }

  const forward = incident.allowedTransitions.filter((t) => t !== 'CLOSED');
  const closable = incident.allowedTransitions.includes('CLOSED');
  return (
    <section className="card">
      <div className="panel-title">
        <h2>Ciclo de vida</h2>
        <span className="small faint">{incident.status === 'CLOSED' ? 'Encerrado (estado terminal)' : `Próximos estados a partir de ${INCIDENT_STATUS_META[incident.status].label.toLowerCase()}`}</span>
      </div>
      {incident.status === 'CLOSED' ? (
        <div className="grid" style={{ gap: '0.5rem' }}>
          <p className="small muted" style={{ margin: 0 }}>
            Encerrado em {incident.closedAt ? formatDateTime(incident.closedAt) : '—'} como <strong>{incident.classification ? CLASSIFICATION_LABEL[incident.classification] : '—'}</strong>.
            Notas de lições aprendidas continuam permitidas.
          </p>
          {incident.resolutionSummary && <blockquote className="resolution">{incident.resolutionSummary}</blockquote>}
        </div>
      ) : (
        <>
          {forward.length > 0 && (
            <label className="field" htmlFor={ids.reason} style={{ marginBottom: '0.75rem' }}>
              <span>Motivo (opcional, registrado na linha do tempo)</span>
              <input id={ids.reason} className="input" value={reason} maxLength={1000} onChange={(e) => setReason(e.target.value)} />
            </label>
          )}
          <div className="action-row">
            {forward.map((t) => (
              <button key={t} type="button" className="btn btn-primary btn-sm" disabled={busy} onClick={() => void move(t)}>
                <Icon name={INCIDENT_STATUS_META[t].icon} /> {INCIDENT_STATUS_META[t].verb}
              </button>
            ))}
            {closable && (
              <button
                type="button"
                className={`btn btn-sm ${closing ? 'btn-primary' : 'btn-ghost'}`}
                disabled={busy || !canClose}
                aria-pressed={closing}
                onClick={() => {
                  setClosing((v) => !v);
                  setClassification(allowedClasses.length === 1 ? allowedClasses[0] : '');
                }}
              >
                <Icon name="circle-check" /> Encerrar…
              </button>
            )}
          </div>
          {closable && !canClose && (
            <p className="small muted" style={{ margin: '0.75rem 0 0' }}>
              <span aria-hidden="true">⊘ </span>Encerrar incidente <strong>crítico</strong> exige o perfil {ROLE_LABEL.SOC_MANAGER}; o perfil atual é{' '}
              {ROLE_LABEL[role]}.
            </p>
          )}
          {!closable && incident.status !== 'OPEN' && (
            <p className="small faint" style={{ margin: '0.75rem 0 0' }}>
              Verdadeiro positivo só encerra depois de contenção, erradicação e recuperação.
            </p>
          )}
          {closing && (
            <form
              className="reason-form"
              onSubmit={(e) => {
                e.preventDefault();
                if (classification && summary.trim()) void move('CLOSED');
              }}
            >
              <label className="field" htmlFor={ids.cls}>
                <span>Classificação final</span>
                <select id={ids.cls} className="select" value={classification} onChange={(e) => setClassification(e.target.value as IncidentClassification)} required>
                  <option value="" disabled>
                    Escolha…
                  </option>
                  {allowedClasses.map((c) => (
                    <option key={c} value={c}>
                      {CLASSIFICATION_LABEL[c]}
                    </option>
                  ))}
                </select>
              </label>
              <label className="field" htmlFor={ids.sum}>
                <span>Resumo da resolução (obrigatório)</span>
                <textarea id={ids.sum} className="textarea" value={summary} maxLength={4000} onChange={(e) => setSummary(e.target.value)} required />
              </label>
              <div className="action-row">
                <button type="submit" className="btn btn-primary btn-sm" disabled={busy || !classification || !summary.trim()}>
                  Encerrar incidente
                </button>
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => setClosing(false)}>
                  Cancelar
                </button>
                <span className="counter">{summary.length}/4000</span>
              </div>
            </form>
          )}
        </>
      )}
      {error && <ErrorState compact error={error} />}
    </section>
  );
}

function PlaybookPanel({
  gateway,
  incident,
  recommendations,
  onApplied,
}: {
  gateway: DataGateway;
  incident: IncidentResponse;
  recommendations: IncidentPlaybookRecommendation[];
  onApplied: Applied;
}) {
  const [chosen, setChosen] = useState(0);
  const [running, setRunning] = useState<string | null>(null);
  const [error, setError] = useState<ApiError | null>(null);
  if (recommendations.length === 0) {
    return (
      <section className="card">
        <h2 className="panel-h">Playbook</h2>
        <EmptyState title="Nenhum playbook cobre as regras deste incidente." />
      </section>
    );
  }
  const rec = recommendations[Math.min(chosen, recommendations.length - 1)];
  const enabled = acceptsResponseActions(incident.status);
  const executed = (stepId: string) => incident.playbookExecutions.find((e) => e.playbookId === rec.playbookId && e.stepId === stepId);
  const done = rec.steps.filter((s) => executed(s.stepId) || s.executed).length;

  async function execute(stepId: string) {
    setRunning(stepId);
    setError(null);
    try {
      const updated = await gateway.executeStep(incident.incidentId, rec.playbookId, stepId);
      onApplied(updated, 'Passo registrado (execução simulada: nenhuma ação real foi feita).');
    } catch (err) {
      setError(toApiError(err));
    } finally {
      setRunning(null);
    }
  }

  return (
    <section className="card">
      <div className="panel-title">
        <h2>Playbook {rec.rank === 1 ? 'recomendado' : `alternativo #${rec.rank}`}</h2>
        <span className="small faint">
          {done}/{rec.steps.length} passos
        </span>
      </div>
      {recommendations.length > 1 && (
        <div className="segmented" role="group" aria-label="Playbooks recomendados" style={{ marginBottom: '1rem' }}>
          {recommendations.map((r, i) => (
            <button key={r.playbookId} type="button" aria-pressed={i === chosen} onClick={() => setChosen(i)}>
              #{r.rank} {r.name}
            </button>
          ))}
        </div>
      )}
      <h3 style={{ marginBottom: '0.25rem' }}>{rec.name}</h3>
      <p className="small muted">{rec.description}</p>
      <p className="small faint">
        <span aria-hidden="true">ⓘ </span>
        {rec.rationale}
      </p>
      <div className="progress" role="progressbar" aria-valuemin={0} aria-valuemax={rec.steps.length} aria-valuenow={done} aria-label="Passos executados">
        <span style={{ width: `${(done / rec.steps.length) * 100}%` }} />
      </div>
      {!enabled && (
        <p className="small muted">
          {incident.status === 'OPEN'
            ? 'Inicie a investigação para executar passos do playbook.'
            : 'Incidente encerrado: passos não podem mais ser executados.'}
        </p>
      )}
      {groupStepsByPhase(rec.steps).map((group) => (
        <div key={group.phase} className="phase-group">
          <div className="phase-name">{PHASE_LABEL[group.phase]}</div>
          <ol className="steps">
            {group.steps.map((step) => {
              const run = executed(step.stepId);
              const isDone = Boolean(run) || step.executed;
              return (
                <li key={step.stepId} className={isDone ? 'done' : ''}>
                  <span className="step-mark" aria-hidden="true">
                    {isDone ? <Icon name="check" /> : step.order}
                  </span>
                  <div className="step-body">
                    <div className="step-top">
                      <strong>{step.title}</strong>
                      <span className="chip">{step.automated ? `${ACTION_TYPE_LABEL[step.actionType] ?? step.actionType} · simulado` : 'checklist'}</span>
                    </div>
                    <p className="small muted">{step.description}</p>
                    {run ? (
                      <p className="small faint step-outcome">
                        {run.outcome} <br />
                        {run.executedBy} · {formatDateTime(run.executedAt)}
                      </p>
                    ) : isDone ? (
                      <p className="small faint">Executado.</p>
                    ) : (
                      <button type="button" className="btn btn-ghost btn-sm" disabled={!enabled || running !== null} onClick={() => void execute(step.stepId)}>
                        {running === step.stepId ? (
                          'Executando…'
                        ) : step.automated ? (
                          <>
                            <Icon name="play" /> Executar (simulado)
                          </>
                        ) : (
                          <>
                            <Icon name="check" /> Marcar como feito
                          </>
                        )}
                      </button>
                    )}
                  </div>
                </li>
              );
            })}
          </ol>
        </div>
      ))}
      {error && <ErrorState compact error={error} />}
    </section>
  );
}

function TimelinePanel({ gateway, incident, onApplied }: { gateway: DataGateway; incident: IncidentResponse; onApplied: Applied }) {
  const [text, setText] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);
  const noteId = useId();
  const entries = [...incident.timeline].reverse();

  async function add() {
    setBusy(true);
    setError(null);
    try {
      const updated = await gateway.addNote(incident.incidentId, text.trim());
      setText('');
      onApplied(updated, 'Nota adicionada à linha do tempo.');
    } catch (err) {
      setError(toApiError(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <section className="card">
      <div className="panel-title">
        <h2>Linha do tempo</h2>
        <span className="small faint">{incident.timeline.length} registros, só acréscimo</span>
      </div>
      <form
        className="note-form"
        onSubmit={(e) => {
          e.preventDefault();
          if (text.trim()) void add();
        }}
      >
        <label htmlFor={noteId} className="sr-only">
          Nova nota do analista
        </label>
        <textarea id={noteId} className="textarea" placeholder="Nota do analista: hipótese, contato com o titular, decisão…" value={text} maxLength={4000} onChange={(e) => setText(e.target.value)} />
        <div className="action-row">
          <button type="submit" className="btn btn-ghost btn-sm" disabled={busy || !text.trim()}>
            <Icon name="pencil" /> Adicionar nota
          </button>
          <span className="counter">{text.length}/4000</span>
        </div>
        {error && <ErrorState compact error={error} />}
      </form>
      <ol className="timeline">
        {entries.map((entry) => (
          <li key={entry.entryId} className={`tl-${entry.type.toLowerCase()}`}>
            <span className="tl-icon" aria-hidden="true">
              <Icon name={TIMELINE_LABEL[entry.type].icon} />
            </span>
            <div>
              <div className="small faint">
                <strong className="tl-type">{TIMELINE_LABEL[entry.type].label}</strong> · {formatDateTime(entry.at)} · <span className="mono">{entry.actor}</span>
              </div>
              <p className={entry.type === 'NOTE' ? 'tl-note' : 'small muted'}>{entry.message}</p>
            </div>
          </li>
        ))}
      </ol>
    </section>
  );
}

function LinkedAlerts({ incident, alerts }: { incident: IncidentResponse; alerts: (AlertResponse | null)[] }) {
  return (
    <section className="card">
      <div className="panel-title">
        <h2>Alertas vinculados</h2>
        <span className="small faint">{incident.alertIds.length}</span>
      </div>
      <ul className="linked-alerts">
        {incident.alertIds.map((id, i) => {
          const alert = alerts[i];
          return (
            <li key={id}>
              <Link to={`/soc/alertas?alerta=${id}`}>
                {alert ? (
                  <>
                    <span className="incident-mini-top">
                      <SeverityBadge severity={alert.severity} score={alert.riskScore} />
                      <AlertStatusPill status={alert.status} />
                    </span>
                    <strong>{alert.ruleName}</strong>
                    <span className="small faint mono">
                      {alert.ruleId} · {alert.actorUserId}
                    </span>
                  </>
                ) : (
                  <span className="mono small">{id}</span>
                )}
              </Link>
            </li>
          );
        })}
      </ul>
    </section>
  );
}

function EvidencePanel({ incident }: { incident: IncidentResponse }) {
  return (
    <section className="card">
      <details className="evidence-details">
        <summary>
          <h2>Evidências</h2>
          <span className="small faint">{incident.evidence.length} itens <Icon name="chevron-down" /></span>
        </summary>
        <ul className="evidence-list">
          {incident.evidence.map((e) => (
            <li key={e.evidenceId}>
              <span className="chip">{e.type === 'ALERT' ? 'alerta' : e.type === 'SECURITY_EVENT' ? 'evento' : 'artefato'}</span>
              <div>
                <div className="small">{e.description}</div>
                <CopyText value={e.reference} />
              </div>
            </li>
          ))}
        </ul>
        <p className="small faint" style={{ marginBottom: 0 }}>
          Correlation ids: {incident.correlationIds.map((c) => shortId(c)).join(', ')} · usuários afetados: {incident.affectedUserIds.join(', ')}
        </p>
      </details>
    </section>
  );
}
