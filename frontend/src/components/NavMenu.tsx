import { useEffect, useId, useRef, useState } from 'react';
import { Link, NavLink, useLocation } from 'react-router-dom';
import { dismissNotice, useSession } from '../lib/session';
import { ROLE_LABEL } from '../lib/socFormat';
import { Icon } from './Icon';

export interface NavItem {
  to: string;
  label: string;
  end?: boolean;
  hint?: string;
}

/**
 * Grupo de links da navegacao: menu suspenso no desktop (botao com aria-expanded, fecha
 * com Esc, clique fora ou troca de rota) e secao rotulada, sempre aberta, no menu mobile.
 */
export function NavGroup({ label, items }: { label: string; items: NavItem[] }) {
  const [open, setOpen] = useState(false);
  const location = useLocation();
  const ref = useRef<HTMLLIElement>(null);
  const menuId = useId();
  const active = items.some((item) => (item.end ? location.pathname === item.to : location.pathname.startsWith(item.to)));

  // oxlint-disable-next-line react/set-state-in-effect -- fecha o submenu quando a rota muda
  useEffect(() => setOpen(false), [location.pathname]);
  useEffect(() => {
    if (!open) return;
    const onPointer = (e: PointerEvent) => {
      if (!ref.current?.contains(e.target as Node)) setOpen(false);
    };
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        setOpen(false);
        ref.current?.querySelector<HTMLButtonElement>('.nav-group-toggle')?.focus();
      }
    };
    document.addEventListener('pointerdown', onPointer);
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('pointerdown', onPointer);
      document.removeEventListener('keydown', onKey);
    };
  }, [open]);

  return (
    <li className={`nav-group${open ? ' open' : ''}`} ref={ref}>
      <button
        type="button"
        className={`nav-group-toggle${active ? ' active' : ''}`}
        aria-expanded={open}
        aria-controls={menuId}
        onClick={() => setOpen((v) => !v)}
      >
        {label}
        <span className="nav-caret" aria-hidden="true">
          <Icon name="chevron-down" size={14} />
        </span>
      </button>
      <span className="nav-group-label" aria-hidden="true">
        {label}
      </span>
      <ul id={menuId} className="nav-group-menu">
        {items.map((item) => (
          <li key={item.to}>
            <NavLink to={item.to} end={item.end}>
              <span>{item.label}</span>
              {item.hint && <small>{item.hint}</small>}
            </NavLink>
          </li>
        ))}
      </ul>
    </li>
  );
}

/** Indicador do modo (Demonstração / Ao vivo) que leva a tela de entrada. */
export function ModePill() {
  const session = useSession();
  const live = session.mode === 'LIVE' && session.live;
  const label = session.restoring ? 'Conectando…' : live ? 'Ao vivo' : 'Demo';
  const detail = live ? ROLE_LABEL[session.live!.me.role] : ROLE_LABEL[session.demoRole];
  return (
    <Link
      to="/entrar"
      className={`mode-pill${live ? ' is-live' : ''}`}
      aria-label={live ? `Modo ao vivo como ${session.live!.me.username} (${detail}). Gerenciar sessão` : `Modo demonstração, perfil ${detail}. Entrar ou trocar perfil`}
    >
      <span className={`mode-dot${live ? ' live' : ''}`} aria-hidden="true" />
      <span className="mode-pill-label">{label}</span>
      <span className="mode-pill-role">· {detail}</span>
    </Link>
  );
}

/** Aviso de sessao (ex.: expirada) logo abaixo da navegacao. */
export function SessionNotice() {
  const { notice } = useSession();
  if (!notice) return null;
  return (
    <div className="session-notice" role="status">
      <div className="container session-notice-inner">
        <span>
          <span aria-hidden="true">! </span>
          {notice}
        </span>
        <span className="session-notice-actions">
          <Link to="/entrar" onClick={dismissNotice}>
            Entrar
          </Link>
          <button type="button" onClick={dismissNotice} aria-label="Dispensar aviso">
            <Icon name="x" size={14} />
          </button>
        </span>
      </div>
    </div>
  );
}
