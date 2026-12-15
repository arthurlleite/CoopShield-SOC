import { lazy, Suspense, type ReactNode } from 'react';
import { Link, Route, Routes } from 'react-router-dom';
import { Layout } from './components/Layout';
import { AboutPage } from './pages/AboutPage';
import { ArchitecturePage } from './pages/ArchitecturePage';
import { AttackPage } from './pages/AttackPage';
import { AuditPage } from './pages/AuditPage';
import { HomePage } from './pages/HomePage';
import { RiskPage } from './pages/RiskPage';
import { ThreatsPage } from './pages/ThreatsPage';

// Paginas do SOC (Demo/Live) em chunks proprios: a pagina inicial nao carrega o motor da demonstracao.
const LoginPage = lazy(() => import('./pages/LoginPage'));
const SocDashboardPage = lazy(() => import('./pages/SocDashboardPage'));
const AlertsPage = lazy(() => import('./pages/AlertsPage'));
const IncidentsPage = lazy(() => import('./pages/IncidentsPage'));
const IncidentPage = lazy(() => import('./pages/IncidentPage'));
const LabPage = lazy(() => import('./pages/LabPage'));
const DataProtectionPage = lazy(() => import('./pages/DataProtectionPage'));

function Lazy({ children }: { children: ReactNode }) {
  return (
    <Suspense
      fallback={
        <div className="container loader" role="status">
          Carregando…
        </div>
      }
    >
      {children}
    </Suspense>
  );
}

function NotFound() {
  return (
    <div className="container loader" style={{ textAlign: 'center' }}>
      <div>
        <h1>404</h1>
        <p className="muted">Página não encontrada.</p>
        <Link className="btn btn-ghost" to="/">
          Voltar ao início
        </Link>
      </div>
    </div>
  );
}

export default function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<HomePage />} />
        <Route path="auditoria" element={<AuditPage />} />
        <Route path="risco" element={<RiskPage />} />
        <Route path="ameacas" element={<ThreatsPage />} />
        <Route path="ataque" element={<AttackPage />} />
        <Route path="arquitetura" element={<ArchitecturePage />} />
        <Route path="sobre" element={<AboutPage />} />
        <Route path="entrar" element={<Lazy><LoginPage /></Lazy>} />
        <Route path="soc" element={<Lazy><SocDashboardPage /></Lazy>} />
        <Route path="soc/alertas" element={<Lazy><AlertsPage /></Lazy>} />
        <Route path="soc/incidentes" element={<Lazy><IncidentsPage /></Lazy>} />
        <Route path="soc/incidentes/:id" element={<Lazy><IncidentPage /></Lazy>} />
        <Route path="laboratorio" element={<Lazy><LabPage /></Lazy>} />
        <Route path="protecao-de-dados" element={<Lazy><DataProtectionPage /></Lazy>} />
        <Route path="*" element={<NotFound />} />
      </Route>
    </Routes>
  );
}
