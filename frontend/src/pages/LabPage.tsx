import { useEffect, useId, useRef, useState, type ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { CopyText, EmptyState, ErrorState, LoadingBlock, PageHead, RequireCapability, SeverityBadge } from '../components/soc';
import type { ApiError } from '../lib/api/client';
import type { AlertResponse, CharacterResponse, DetectionMatchResponse, RiskAssessmentResponse, RunResponse, ScenarioResponse } from '../lib/api/types';
import type { DemoEvent } from '../lib/demo/engine';
import { formatTime } from '../lib/format';
import { useGateway, type DataGateway } from '../lib/gateway';
import { effectiveRole, useSession } from '../lib/session';
import { RISK_FACTOR_LABEL, ROLE_LABEL, SCENARIO_ICON, shortId, techniqueId } from '../lib/socFormat';
import { can } from '../lib/socModel';
import { toApiError, useResource } from '../lib/useResource';
import { Icon } from '../components/Icon';

export default function LabPage() {
  return (
    <>
      <PageHead
        eyebrow="Laboratório de simulação"
        title="Laboratório"
        lead="Selecione um personagem e um cenário sintético. Os eventos percorrem o mesmo fluxo dos eventos de produção: ingestão, detecção por regra, pontuação de risco e alerta no SOC."
      />
      <div className="container soc-page">
        <RequireCapability capability="lab.run" what="O laboratório">
          <Lab />
        </RequireCapability>
      </div>
    </>
  );
}

interface Catalog {
  scenarios: ScenarioResponse[];
  characters: CharacterResponse[];
}

type PipelineEvent = Omit<DemoEvent, 'revealAt'>;

interface Snapshot {
  run: RunResponse;
  events: PipelineEvent[] | null;
  matches: DetectionMatchResponse[];
  assessments: RiskAssessmentResponse[];
  alerts: AlertResponse[] | null;
}

function Lab() {
  const gateway = useGateway();
  const catalog = useResource<Catalog>(async () => {
    const [scenarios, characters] = await Promise.all([gateway.scenarios(), gateway.characters()]);
    return { scenarios, characters };
  }, [gateway]);

  if (catalog.status === 'loading') {
    return (
      <div className="card">
        <LoadingBlock lines={6} label="Carregando cenários…" />
      </div>
    );
  }
  if (!catalog.data) return <ErrorState error={catalog.error!} onRetry={catalog.reload} />;
  return <LabRunner key={gateway.mode} gateway={gateway} catalog={catalog.data} />;
}

function LabRunner({ gateway, catalog }: { gateway: DataGateway; catalog: Catalog }) {
  const session = useSession();
  const seesAlerts = can(effectiveRole(session), 'soc.alerts');
  const [scenarioId, setScenarioId] = useState(catalog.scenarios.find((s) => s.id === 'account-compromised')?.id ?? catalog.scenarios[0]?.id ?? '');
  const [characterId, setCharacterId] = useState(catalog.characters.find((c) => c.id === 'fernanda-lima')?.id ?? catalog.characters[0]?.id ?? '');
  const scenario = catalog.scenarios.find((s) => s.id === scenarioId);
  const [eventCount, setEventCount] = useState<number>(scenario?.defaultEventCount ?? 3);
  const [snapshot, setSnapshot] = useState<Snapshot | null>(null);
  const [polling, setPolling] = useState(false);
  const [starting, setStarting] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);
  const ids = { character: useId(), count: useId() };
  const idleSince = useRef<number | null>(null);
  const lastSize = useRef(0);

  const validCount = Number.isInteger(eventCount) && eventCount >= 1 && eventCount <= 100;

  async function start() {
    setStarting(true);
    setError(null);
    setSnapshot(null);
    try {
      const run = await gateway.startRun({ scenarioId, characterId, eventCount });
      setSnapshot({ run, events: [], matches: [], assessments: [], alerts: seesAlerts ? [] : null });
      idleSince.current = null;
      lastSize.current = 0;
      setPolling(true);
    } catch (err) {
      setError(toApiError(err));
    } finally {
      setStarting(false);
    }
  }

  // Acompanha o pipeline pelo correlationId ate ele "assentar" (nada novo por alguns segundos).
  useEffect(() => {
    if (!polling || !snapshot) return;
    const { runId, correlationId } = snapshot.run;
    let alive = true;
    const settleMs = gateway.mode === 'LIVE' ? 12_000 : 2_500;
    const tick = async () => {
      try {
        const [run, events, matches, assessments, alerts] = await Promise.all([
          gateway.run(runId),
          gateway.runEvents(correlationId),
          gateway.matches(correlationId),
          gateway.assessments(correlationId),
          seesAlerts ? gateway.alerts({ limit: 500 }).then((list) => list.filter((a) => a.correlationId === correlationId)) : Promise.resolve(null),
        ]);
        if (!alive) return;
        setSnapshot({ run, events, matches, assessments, alerts });
        const size = (events?.length ?? run.publishedEventCount) + matches.length + assessments.length + (alerts?.length ?? 0);
        const now = Date.now();
        if (size !== lastSize.current || run.status === 'RUNNING') {
          lastSize.current = size;
          idleSince.current = now;
        } else if (idleSince.current && now - idleSince.current > settleMs) {
          setPolling(false);
        }
      } catch (err) {
        if (alive) {
          setError(toApiError(err));
          setPolling(false);
        }
      }
    };
    void tick();
    const timer = window.setInterval(() => void tick(), gateway.mode === 'LIVE' ? 1500 : 450);
    return () => {
      alive = false;
      window.clearInterval(timer);
    };
    // O snapshot muda a cada ciclo; o efeito so reinicia por execucao (runId).
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [polling, snapshot?.run.runId, gateway, seesAlerts]);

  return (
    <div className="lab-grid">
      <section className="card lab-config" aria-labelledby="lab-config-title">
        <h2 id="lab-config-title" className="panel-h">
          1. Monte o cenário
        </h2>
        <fieldset className="scenario-pick">
          <legend className="field-label">Cenário</legend>
          <div className="scenario-grid">
            {catalog.scenarios.map((s) => (
              <label key={s.id} className={`scenario-option${s.id === scenarioId ? ' selected' : ''}`}>
                <input
                  type="radio"
                  name="scenario"
                  value={s.id}
                  checked={s.id === scenarioId}
                  onChange={() => {
                    setScenarioId(s.id);
                    setEventCount(s.defaultEventCount);
                  }}
                />
                <span className="scenario-icon" aria-hidden="true">
                  <Icon name={SCENARIO_ICON[s.id] ?? 'circle'} size={18} />
                </span>
                <span className="scenario-text">
                  <strong>{s.name}</strong>
                  <span className="small faint">{s.description}</span>
                </span>
              </label>
            ))}
          </div>
        </fieldset>
        <div className="lab-row">
          <label className="field" htmlFor={ids.character}>
            <span>Personagem (ator dos eventos)</span>
            <select id={ids.character} className="select" value={characterId} onChange={(e) => setCharacterId(e.target.value)}>
              {catalog.characters.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.displayName} · {c.unit}
                </option>
              ))}
            </select>
          </label>
          <label className="field" htmlFor={ids.count}>
            <span>Eventos</span>
            <input
              id={ids.count}
              className="input"
              type="number"
              min={1}
              max={100}
              value={Number.isNaN(eventCount) ? '' : eventCount}
              onChange={(e) => setEventCount(e.target.valueAsNumber)}
              aria-invalid={!validCount}
            />
            <span className="hint">1 a 100 · padrão {scenario?.defaultEventCount}</span>
          </label>
          <button type="button" className="btn btn-primary" disabled={starting || polling || !validCount || !scenarioId || !characterId} onClick={() => void start()}>
            {starting ? (
              'Publicando…'
            ) : polling ? (
              'Pipeline em andamento…'
            ) : (
              <>
                <Icon name="play" /> Executar cenário
              </>
            )}
          </button>
        </div>
        {error && <ErrorState compact error={error} />}
        <p className="small faint" style={{ margin: 0 }}>
          {gateway.mode === 'LIVE'
            ? 'Ao vivo: POST /api/v1/simulation/runs publica no Kafka; a tela consulta detecções, avaliações e alertas pelo correlationId.'
            : 'Demonstração: o motor local publica os eventos e roda as mesmas 15 regras e o mesmo cálculo de risco do backend.'}
        </p>
      </section>

      <section className="card lab-pipeline" aria-labelledby="lab-flow-title" aria-busy={polling}>
        <div className="panel-title">
          <h2 id="lab-flow-title" className="panel-h">
            2. Acompanhe o pipeline
          </h2>
          {snapshot && (
            <span className="refresh-meta">
              {polling ? <span className="spinner" aria-hidden="true" /> : <Icon name="check" />}
              {polling ? 'acompanhando' : 'pipeline assentado'} · correlation <CopyText value={snapshot.run.correlationId} label={shortId(snapshot.run.correlationId)} />
            </span>
          )}
        </div>
        {!snapshot ? (
          <EmptyState icon="play" title="Nenhuma execução ainda.">
            Execute um cenário: os eventos entram à esquerda e o que eles provocam aparece em cada etapa, conforme chega.
          </EmptyState>
        ) : (
          <Pipeline snapshot={snapshot} polling={polling} seesAlerts={seesAlerts} role={effectiveRole(session)} />
        )}
      </section>
    </div>
  );
}

function Stage({ index, title, count, active, children }: { index: number; title: string; count: number; active: boolean; children: ReactNode }) {
  return (
    <div className={`stage${active ? ' active' : ''}${count > 0 ? ' has' : ''}`}>
      <div className="stage-head">
        <span className="stage-index">{String(index).padStart(2, '0')}</span>
        <span className="stage-title">{title}</span>
        <span className="stage-count" aria-live="polite">
          {count}
        </span>
      </div>
      <div className="stage-flow" aria-hidden="true">
        <span />
      </div>
      <ul className="stage-items">{children}</ul>
    </div>
  );
}

function Pipeline({ snapshot, polling, seesAlerts, role }: { snapshot: Snapshot; polling: boolean; seesAlerts: boolean; role: ReturnType<typeof effectiveRole> }) {
  const { run, events, matches, assessments, alerts } = snapshot;
  const eventTotal = events?.length ?? run.publishedEventCount;
  return (
    <>
      <div className="pipeline-flow">
        <Stage index={1} title="Eventos publicados" count={eventTotal} active={polling && run.status === 'RUNNING'}>
          {events
            ? events.map((e) => (
                <li key={e.eventId} className="item item-event">
                  <span className={`outcome ${e.outcome === 'SUCCESS' ? 'ok' : 'fail'}`} aria-label={e.outcome === 'SUCCESS' ? 'sucesso' : 'falha'}>
                    <Icon name={e.outcome === 'SUCCESS' ? 'check' : 'x'} />
                  </span>
                  <span className="mono">{e.eventType}</span>
                  <span className="faint">{formatTime(e.occurredAt)}</span>
                  {Object.entries(e.metadata)
                    .filter(([, v]) => v.startsWith('tok_'))
                    .map(([k, v]) => (
                      <Link key={k} className="token-link" to={`/protecao-de-dados?token=${encodeURIComponent(v)}&correlationId=${run.correlationId}`} title="Campo sensível tokenizado: solicitar destokenização">
                        {k}: {v.slice(0, 14)}…
                      </Link>
                    ))}
                </li>
              ))
            : Array.from({ length: Math.min(eventTotal, 40) }, (_, i) => (
                <li key={i} className="item item-dot" aria-hidden="true">
                  <Icon name="circle" size={8} filled />
                </li>
              ))}
          {!events && eventTotal > 0 && <li className="small faint">A API não expõe os eventos; contagem do run.</li>}
        </Stage>
        <Stage index={2} title="Detecções" count={matches.length} active={polling && matches.length > 0}>
          {matches.map((m) => (
            <li key={m.matchId} className="item">
              <SeverityBadge severity={m.severity} />
              <strong className="item-title">{m.ruleName}</strong>
              <span className="small faint">
                {m.ruleId} · {techniqueId(m.mitreTechnique)} {m.mitreTactic} · observado {m.observedValue} / limite {m.threshold}
              </span>
            </li>
          ))}
        </Stage>
        <Stage index={3} title="Risco" count={assessments.length} active={polling && assessments.length > 0}>
          {assessments.map((a) => (
            <li key={a.assessmentId} className="item">
              <span className="score-line">
                <strong className="score">{a.score}</strong>
                <span className="small faint">{a.ruleId}</span>
              </span>
              <span className="factor-mini" aria-label={a.factors.map((f) => `${RISK_FACTOR_LABEL[f.name] ?? f.name} +${f.points}`).join(', ')}>
                {a.factors
                  .filter((f) => f.points > 0)
                  .map((f) => (
                    <span key={f.name} style={{ width: `${f.points}%` }} title={`${RISK_FACTOR_LABEL[f.name] ?? f.name} +${f.points}`} />
                  ))}
              </span>
              <span className="small faint">{a.factors.filter((f) => f.points > 0).map((f) => `${RISK_FACTOR_LABEL[f.name] ?? f.name} +${f.points}`).join(' · ')}</span>
            </li>
          ))}
        </Stage>
        <Stage index={4} title="Alertas no SOC" count={alerts?.length ?? 0} active={polling && (alerts?.length ?? 0) > 0}>
          {alerts ? (
            alerts.map((a) => (
              <li key={a.alertId} className="item">
                <span className="incident-mini-top">
                  <SeverityBadge severity={a.severity} />
                  <span className={`prio prio-${a.priority}`}>{a.priority}</span>
                </span>
                <Link className="item-title" to={`/soc/alertas?alerta=${a.alertId}`}>
                  {a.ruleName}
                </Link>
                <span className="small faint">risco {a.riskScore}</span>
              </li>
            ))
          ) : (
            <li className="small faint">
              Alertas são visíveis só para analistas e gerência do SOC (perfil atual: {ROLE_LABEL[role]}).
            </li>
          )}
        </Stage>
      </div>
      {!polling && (
        <div className="lab-summary" role="status">
          {matches.length === 0 ? (
            <span>
              <Icon name="circle-check" className="icon-lead" />
              {eventTotal} evento{eventTotal === 1 ? '' : 's'} publicado{eventTotal === 1 ? '' : 's'} e nenhuma regra acionada: comportamento dentro da linha de base (ou abaixo do limite das regras).
            </span>
          ) : (
            <span>
              <Icon name="triangle-alert" className="icon-lead" />
              {eventTotal} eventos → {matches.length} detecç{matches.length === 1 ? 'ão' : 'ões'} → {assessments.length} avaliaç{assessments.length === 1 ? 'ão' : 'ões'} de risco
              {alerts ? ` → ${alerts.length} alerta${alerts.length === 1 ? '' : 's'}` : ''}.
            </span>
          )}
          {seesAlerts && alerts && alerts.length > 0 && (
            <Link className="btn btn-ghost btn-sm" to="/soc/alertas">
              Triar no centro de alertas <Icon name="arrow-right" />
            </Link>
          )}
        </div>
      )}
    </>
  );
}
