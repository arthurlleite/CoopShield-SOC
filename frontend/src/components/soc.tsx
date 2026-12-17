import { useEffect, useId, useRef, useState, type CSSProperties, type ReactNode } from 'react';
import { createPortal } from 'react-dom';
import { Link } from 'react-router-dom';
import type { ApiError } from '../lib/api/client';
import { describeBaseUrl } from '../lib/api/client';
import type { AlertStatus, IncidentStatus, RiskFactorResponse, Severity } from '../lib/api/types';
import { LEVELS } from '../lib/format';
import type { IconName } from '../lib/icons';
import { effectiveRole, useSession } from '../lib/session';
import { ALERT_STATUS_META, INCIDENT_STATUS_META, RISK_FACTOR_LABEL, ROLE_LABEL, type StatusMeta } from '../lib/socFormat';
import { can, rolesFor, type Capability } from '../lib/socModel';
import '../styles/soc.css';
import { Icon } from './Icon';

/** Severidade da API usa a mesma regua de niveis do site (icone + rotulo + cor). */
export function SeverityBadge({ severity, score }: { severity: Severity; score?: number }) {
  const meta = LEVELS[severity];
  return (
    <span className="level" style={{ '--level-color': meta.color } as CSSProperties}>
      <span className="level-icon" aria-hidden="true">
        <Icon name={meta.icon} />
      </span>
      {meta.label}
      {score !== undefined && <span className="faint">· {score}</span>}
    </span>
  );
}

function StatusPill({ meta, tone }: { meta: StatusMeta; tone: 'active' | 'escalated' | 'done' }) {
  return (
    <span className={`status-pill status-${tone}`}>
      <Icon name={meta.icon} />
      {meta.label}
    </span>
  );
}

export const AlertStatusPill = ({ status }: { status: AlertStatus }) => (
  <StatusPill meta={ALERT_STATUS_META[status]} tone={status === 'ESCALATED' ? 'escalated' : status === 'RESOLVED' || status === 'FALSE_POSITIVE' ? 'done' : 'active'} />
);

export const IncidentStatusPill = ({ status }: { status: IncidentStatus }) => (
  <StatusPill meta={INCIDENT_STATUS_META[status]} tone={status === 'CLOSED' ? 'done' : status === 'OPEN' || status === 'INVESTIGATING' ? 'active' : 'escalated'} />
);

export function Skeleton({ lines = 3, height = 14 }: { lines?: number; height?: number }) {
  return (
    <div className="skeleton" aria-hidden="true">
      {Array.from({ length: lines }, (_, i) => (
        <span key={i} style={{ height, width: `${92 - ((i * 23) % 40)}%` }} />
      ))}
    </div>
  );
}

export function LoadingBlock({ label = 'Carregando…', lines = 4 }: { label?: string; lines?: number }) {
  return (
    <div role="status" aria-live="polite">
      <span className="sr-only">{label}</span>
      <Skeleton lines={lines} />
    </div>
  );
}

export function EmptyState({ icon = 'inbox', title, children }: { icon?: IconName; title: string; children?: ReactNode }) {
  return (
    <div className="empty-state">
      <span className="empty-icon" aria-hidden="true">
        <Icon name={icon} size={22} />
      </span>
      <strong>{title}</strong>
      {children && <div className="small muted">{children}</div>}
    </div>
  );
}

/** Erro com a categoria, o detalhe do servidor e o correlation id para rastrear nos logs. */
export function ErrorState({ error, onRetry, compact = false }: { error: ApiError; onRetry?: () => void; compact?: boolean }) {
  return (
    <div className={`error-state${compact ? ' compact' : ''}`} role="alert">
      <div>
        <strong>
          <Icon name="circle-x" className="icon-lead" />
          {error.message}
        </strong>
        {error.detail && error.detail !== error.message && <div className="small muted">{error.detail}</div>}
        {error.violations.length > 0 && (
          <ul className="small muted">
            {error.violations.map((v) => (
              <li key={v}>{v}</li>
            ))}
          </ul>
        )}
        <div className="small faint">
          {error.status > 0 && <>HTTP {error.status} · </>}
          correlation id <code className="select-all">{error.correlationId}</code>
          {error.requestId && (
            <>
              {' '}
              · requestId <code className="select-all">{error.requestId}</code>
            </>
          )}
        </div>
      </div>
      {onRetry && (
        <button type="button" className="btn btn-ghost btn-sm" onClick={onRetry}>
          Tentar de novo
        </button>
      )}
    </div>
  );
}

/** Estado claro de "sem permissao" (nunca um erro tecnico) para paginas restritas por perfil. */
export function NoPermission({ capability, what }: { capability: Capability; what: string }) {
  const session = useSession();
  const role = effectiveRole(session);
  return (
    <div className="card no-permission">
      <span className="np-icon" aria-hidden="true">
        ⊘
      </span>
      <div>
        <h2>Sem permissão para este perfil</h2>
        <p className="muted">
          {what} está disponível para {rolesFor(capability).map((r) => ROLE_LABEL[r]).join(', ')}. O perfil atual é{' '}
          <strong>{ROLE_LABEL[role]}</strong>, seguindo o princípio do menor privilégio (
          <a href="https://github.com/arthurlleite/CoopShield-SOC/blob/main/docs/architecture/roles-permissions.md" target="_blank" rel="noreferrer">
            matriz de perfis
          </a>
          ).
        </p>
        <Link className="btn btn-ghost btn-sm" to="/entrar">
          {session.mode === 'DEMO' ? 'Trocar o perfil da demonstração' : 'Entrar com outro usuário'}
        </Link>
      </div>
    </div>
  );
}

/** Renderiza o conteudo apenas se o perfil atual tiver a capacidade. */
export function RequireCapability({ capability, what, children }: { capability: Capability; what: string; children: ReactNode }) {
  const session = useSession();
  if (session.restoring) return <LoadingBlock label="Restaurando a sessão…" />;
  if (!can(effectiveRole(session), capability)) return <NoPermission capability={capability} what={what} />;
  return <>{children}</>;
}

/** Linha discreta que diz de onde vem o dado da pagina. */
export function SourceNote() {
  const session = useSession();
  if (session.mode === 'LIVE' && session.live) {
    return (
      <p className="source-note">
        <span className="mode-dot live" aria-hidden="true" /> Ao vivo: dados da API em <code>{describeBaseUrl(session.live.baseUrl)}</code>, como{' '}
        <strong>{session.live.me.username}</strong>.
      </p>
    );
  }
  return (
    <p className="source-note">
      <span className="mode-dot" aria-hidden="true" /> Demonstração: dados sintéticos gerados e processados no seu navegador, com as mesmas regras
      do backend. Perfil simulado: <strong>{ROLE_LABEL[session.demoRole]}</strong>. <Link to="/entrar">Trocar ou conectar a uma API</Link>
    </p>
  );
}

export function PageHead({ eyebrow, title, lead, children }: { eyebrow: string; title: ReactNode; lead?: ReactNode; children?: ReactNode }) {
  return (
    <header className="page-head page-head-soc">
      <div className="container">
        <div className="eyebrow">{eyebrow}</div>
        <h1>{title}</h1>
        {lead && <p className="lead">{lead}</p>}
        <SourceNote />
        {children}
      </div>
    </header>
  );
}

/** Fatores de risco explicaveis: cada fator com seus pontos (de 100) e o motivo. */
export function RiskFactors({ factors, score }: { factors: RiskFactorResponse[]; score: number }) {
  return (
    <div className="factors">
      <div className="factor-total">
        <span className="small faint">Pontuação final</span>
        <strong>{score}</strong>
        <span className="small faint">/ 100 = soma dos fatores, limitada a 100</span>
      </div>
      <div className="factor-stack" aria-hidden="true">
        {factors
          .filter((f) => f.points > 0)
          .map((f, i) => (
            <span key={f.name} style={{ width: `${f.points}%`, opacity: 1 - i * 0.18 }} title={`${RISK_FACTOR_LABEL[f.name] ?? f.name}: +${f.points}`} />
          ))}
      </div>
      <ul className="factor-list">
        {factors.map((f) => (
          <li key={f.name}>
            <span className="factor-points">+{f.points}</span>
            <div>
              <strong>{RISK_FACTOR_LABEL[f.name] ?? f.name}</strong>
              <div className="small muted">{f.detail}</div>
            </div>
          </li>
        ))}
      </ul>
    </div>
  );
}

/** Painel lateral (dialogo modal): Esc fecha, foco vai para dentro e volta ao fechar. */
export function Drawer({ open, title, onClose, children }: { open: boolean; title: ReactNode; onClose: () => void; children: ReactNode }) {
  const panel = useRef<HTMLDivElement>(null);
  const titleId = useId();
  useEffect(() => {
    if (!open) return;
    const previous = document.activeElement as HTMLElement | null;
    panel.current?.focus();
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
      if (e.key === 'Tab' && panel.current) {
        const focusable = panel.current.querySelectorAll<HTMLElement>('a[href], button:not([disabled]), textarea, input, select, [tabindex="0"]');
        if (focusable.length === 0) return;
        const first = focusable[0];
        const last = focusable[focusable.length - 1];
        if (e.shiftKey && document.activeElement === first) {
          e.preventDefault();
          last.focus();
        } else if (!e.shiftKey && document.activeElement === last) {
          e.preventDefault();
          first.focus();
        }
      }
    };
    document.addEventListener('keydown', onKey);
    document.body.classList.add('no-scroll');
    return () => {
      document.removeEventListener('keydown', onKey);
      document.body.classList.remove('no-scroll');
      previous?.focus();
    };
  }, [open, onClose]);
  if (!open) return null;
  // Portal no body: a transicao de pagina (transform) criaria um contexto de empilhamento abaixo da navegacao.
  return createPortal(
    <div className="drawer-root">
      <div className="drawer-backdrop" onClick={onClose} aria-hidden="true" />
      <div className="drawer" role="dialog" aria-modal="true" aria-labelledby={titleId} ref={panel} tabIndex={-1}>
        <div className="drawer-head">
          <div id={titleId} className="drawer-title">
            {title}
          </div>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Fechar painel">
            <Icon name="x" size={16} />
          </button>
        </div>
        <div className="drawer-body">{children}</div>
      </div>
    </div>,
    document.body,
  );
}

/** Mensagem curta de retorno de uma acao (anunciada a leitores de tela). */
export function Feedback({ message, tone = 'ok' }: { message: string | null; tone?: 'ok' | 'warn' }) {
  if (!message) return null;
  return (
    <div className={`feedback feedback-${tone}`} role="status">
      <Icon name={tone === 'ok' ? 'circle-check' : 'triangle-alert'} /> {message}
    </div>
  );
}

/** Texto curto que vira "copiado" ao clicar (para ids longos). */
export function CopyText({ value, label }: { value: string; label?: string }) {
  const [copied, setCopied] = useState(false);
  return (
    <button
      type="button"
      className="copy-text"
      title="Copiar"
      onClick={() => {
        void navigator.clipboard?.writeText(value).then(() => {
          setCopied(true);
          window.setTimeout(() => setCopied(false), 1400);
        });
      }}
    >
      <code>{label ?? value}</code>
      <span className="faint small" aria-live="polite">
        {copied ? 'copiado' : '⧉'}
      </span>
    </button>
  );
}
