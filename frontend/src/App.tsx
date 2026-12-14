import { Link, Route, Routes } from 'react-router-dom';
import { Layout } from './components/Layout';
import { AboutPage } from './pages/AboutPage';
import { ArchitecturePage } from './pages/ArchitecturePage';
import { AttackPage } from './pages/AttackPage';
import { AuditPage } from './pages/AuditPage';
import { HomePage } from './pages/HomePage';
import { RiskPage } from './pages/RiskPage';
import { ThreatsPage } from './pages/ThreatsPage';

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
        <Route path="*" element={<NotFound />} />
      </Route>
    </Routes>
  );
}
