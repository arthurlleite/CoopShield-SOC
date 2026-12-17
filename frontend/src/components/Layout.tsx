import { useEffect, useState } from 'react';
import { NavLink, Outlet, useLocation } from 'react-router-dom';
import { REPO_URL } from '../data/site';
import { Icon } from './Icon';
import { ScrollProgress } from './Motion';
import { ModePill, NavGroup, SessionNotice, type NavItem } from './NavMenu';
import { useCardTilt } from './useCardTilt';

const LINKS: NavItem[] = [
  { to: '/auditoria', label: 'Auditoria de logs' },
  { to: '/risco', label: 'Risco & KRIs' },
  { to: '/ameacas', label: 'Ameaças ao vivo' },
];

/** Operação do SOC: páginas que funcionam em Demo e em Live Mode. */
const SOC_LINKS: NavItem[] = [
  { to: '/soc', label: 'Painel do SOC', end: true, hint: 'KPIs, MTTD, MTTA e MTTR' },
  { to: '/soc/alertas', label: 'Alertas', hint: 'Triagem e promoção a incidente' },
  { to: '/soc/incidentes', label: 'Incidentes', hint: 'Investigação e playbooks' },
  { to: '/laboratorio', label: 'Laboratório', hint: 'Simulação de cenários de ataque' },
  { to: '/protecao-de-dados', label: 'Proteção de dados', hint: 'Classificação e destokenização' },
];

const MORE_LINKS: NavItem[] = [
  { to: '/ataque', label: 'Anatomia do ataque' },
  { to: '/arquitetura', label: 'Arquitetura' },
  { to: '/sobre', label: 'Sobre' },
];

export function Logo({ className = 'brand-mark' }: { className?: string }) {
  return (
    <svg className={className} viewBox="0 0 32 32" aria-hidden="true">
      <defs>
        <linearGradient id="lg" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stopColor="#36e0c8" />
          <stop offset="1" stopColor="#338ced" />
        </linearGradient>
      </defs>
      <path d="M16 2 4 7v8c0 7.2 5 13 12 15 7-2 12-7.8 12-15V7L16 2Z" fill="none" stroke="url(#lg)" strokeWidth="2.2" />
      <circle cx="16" cy="15" r="4.2" fill="url(#lg)" />
      <path d="M16 6v4.5M16 19.5V24M7.5 15H12M20 15h4.5" stroke="url(#lg)" strokeWidth="1.6" strokeLinecap="round" />
    </svg>
  );
}

export function Layout() {
  const [open, setOpen] = useState(false);
  const location = useLocation();
  useCardTilt();

  useEffect(() => {
    // oxlint-disable-next-line react/set-state-in-effect -- fecha o menu e volta ao topo quando a rota muda
    setOpen(false);
    window.scrollTo({ top: 0 });
  }, [location.pathname]);

  return (
    <>
      <a className="skip-link" href="#conteudo">
        Pular para o conteúdo
      </a>
      <ScrollProgress />
      <header className="nav">
        <nav className="container nav-inner" aria-label="Principal">
          <NavLink to="/" className="brand">
            <Logo />
            <span>CoopShield SOC</span>
          </NavLink>
          <ul id="nav-links" className={`nav-links${open ? ' open' : ''}`}>
            <li>
              <NavLink to="/" end>
                Início
              </NavLink>
            </li>
            <NavGroup label="SOC" items={SOC_LINKS} />
            {LINKS.map((link) => (
              <li key={link.to}>
                <NavLink to={link.to} end={link.end}>
                  {link.label}
                </NavLink>
              </li>
            ))}
            <NavGroup label="Mais" items={MORE_LINKS} />
          </ul>
          <ModePill />
          <a className="nav-gh" href={REPO_URL} target="_blank" rel="noreferrer" aria-label="Código-fonte no GitHub">
            <GitHubIcon />
          </a>
          <button
            className="nav-toggle"
            aria-expanded={open}
            aria-controls="nav-links"
            aria-label={open ? 'Fechar menu' : 'Abrir menu'}
            onClick={() => setOpen((v) => !v)}
          >
            <Icon name={open ? 'x' : 'menu'} size={20} />
          </button>
        </nav>
      </header>
      <SessionNotice />
      <main id="conteudo">
        <div key={location.pathname} className="page-enter">
          <Outlet />
        </div>
      </main>
      <footer className="footer">
        <div className="container footer-inner">
          <span>
            CoopShield SOC · projeto independente, educacional e de portfólio. Todos os dados são <strong>sintéticos</strong>.
          </span>
          <span>
            <a href={REPO_URL} target="_blank" rel="noreferrer">
              Código-fonte
            </a>{' '}
            · Licença MIT
          </span>
        </div>
      </footer>
    </>
  );
}

export function GitHubIcon() {
  return (
    <svg width="16" height="16" viewBox="0 0 16 16" fill="currentColor" aria-hidden="true">
      <path d="M8 0C3.58 0 0 3.58 0 8c0 3.54 2.29 6.53 5.47 7.59.4.07.55-.17.55-.38 0-.19-.01-.82-.01-1.49-2.01.37-2.53-.49-2.69-.94-.09-.23-.48-.94-.82-1.13-.28-.15-.68-.52-.01-.53.63-.01 1.08.58 1.23.82.72 1.21 1.87.87 2.33.66.07-.52.28-.87.51-1.07-1.78-.2-3.64-.89-3.64-3.95 0-.87.31-1.59.82-2.15-.08-.2-.36-1.02.08-2.12 0 0 .67-.21 2.2.82.64-.18 1.32-.27 2-.27.68 0 1.36.09 2 .27 1.53-1.04 2.2-.82 2.2-.82.44 1.1.16 1.92.08 2.12.51.56.82 1.27.82 2.15 0 3.07-1.87 3.75-3.65 3.95.29.25.54.73.54 1.48 0 1.07-.01 1.93-.01 2.2 0 .21.15.46.55.38A8.013 8.013 0 0016 8c0-4.42-3.58-8-8-8z" />
    </svg>
  );
}
