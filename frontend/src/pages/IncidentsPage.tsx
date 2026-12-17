import { useState } from 'react';
import { Link } from 'react-router-dom';
import { EmptyState, ErrorState, IncidentStatusPill, LoadingBlock, PageHead, RequireCapability, SeverityBadge } from '../components/soc';
import type { IncidentStatus } from '../lib/api/types';
import { INCIDENT_STATUSES } from '../lib/api/types';
import { formatDateTime } from '../lib/format';
import { useGateway } from '../lib/gateway';
import { CLASSIFICATION_LABEL, INCIDENT_STATUS_META, shortId } from '../lib/socFormat';
import { timeAgo } from '../lib/threats';
import { useResource } from '../lib/useResource';
import { Icon } from '../components/Icon';

export default function IncidentsPage() {
  return (
    <>
      <PageHead
        eyebrow="Resposta a incidentes"
        title="Incidentes"
        lead="Alertas promovidos viram incidentes com linha do tempo, evidências e playbook recomendado, seguindo as fases do NIST SP 800-61."
      />
      <div className="container soc-page">
        <RequireCapability capability="soc.incidents" what="A investigação de incidentes">
          <IncidentList />
        </RequireCapability>
      </div>
    </>
  );
}

function IncidentList() {
  const gateway = useGateway();
  const [status, setStatus] = useState<IncidentStatus | ''>('');
  const list = useResource(() => gateway.incidents({ status: status || undefined, limit: 200 }), [gateway, status], {
    pollMs: gateway.mode === 'LIVE' ? 15_000 : 10_000,
  });

  return (
    <div className="grid" style={{ gap: '1.25rem' }}>
      <div className="filters">
        <div className="segmented" role="group" aria-label="Filtrar por status">
          <button type="button" aria-pressed={status === ''} onClick={() => setStatus('')}>
            Todos
          </button>
          {INCIDENT_STATUSES.map((s) => (
            <button key={s} type="button" aria-pressed={status === s} onClick={() => setStatus(s)}>
              <Icon name={INCIDENT_STATUS_META[s].icon} />
              {INCIDENT_STATUS_META[s].label}
            </button>
          ))}
        </div>
        <Link className="btn btn-ghost btn-sm" to="/soc/alertas">
          Promover alertas <Icon name="arrow-right" />
        </Link>
      </div>
      {list.status === 'loading' ? (
        <div className="card">
          <LoadingBlock lines={6} />
        </div>
      ) : !list.data ? (
        <ErrorState error={list.error!} onRetry={list.reload} />
      ) : list.data.length === 0 ? (
        <div className="card">
          <EmptyState title="Nenhum incidente com esse filtro.">
            Incidentes nascem da promoção de alertas reconhecidos ou em triagem, no <Link to="/soc/alertas">centro de alertas</Link>.
          </EmptyState>
        </div>
      ) : (
        <ul className="incident-cards">
          {list.data.map((i) => (
            <li key={i.incidentId}>
              <Link className="card card-hover incident-card" to={`/soc/incidentes/${i.incidentId}`}>
                <span className="incident-mini-top">
                  <SeverityBadge severity={i.severity} />
                  <IncidentStatusPill status={i.status} />
                  {i.classification && <span className="chip">{CLASSIFICATION_LABEL[i.classification]}</span>}
                </span>
                <strong className="incident-card-title">{i.title}</strong>
                <span className="small muted">
                  {i.alertIds.length} alerta{i.alertIds.length === 1 ? '' : 's'} · {i.ruleIds.join(', ')} · {i.affectedUserIds.join(', ')}
                </span>
                <span className="small faint">
                  <span className="mono">{shortId(i.incidentId)}</span> · aberto {timeAgo(i.createdAt)} ({formatDateTime(i.createdAt)}) ·{' '}
                  {i.assignee ? <>responsável {i.assignee}</> : 'sem responsável'}
                </span>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
