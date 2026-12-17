import { useId, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ErrorState, Feedback } from '../components/soc';
import { ApiError, describeBaseUrl, normalizeBaseUrl } from '../lib/api/client';
import type { Role } from '../lib/api/types';
import { resetDemo } from '../lib/demo/store';
import { initialApiUrl, login, logout, setDemoRole, syntheticUsername, useSession } from '../lib/session';
import { ROLE_LABEL, ROLE_PERSONA } from '../lib/socFormat';
import { can } from '../lib/socModel';
import { toApiError } from '../lib/useResource';
import '../styles/soc.css';
import { Icon } from '../components/Icon';

/** Senha documentada (backend/README.md) dos usuarios sinteticos semeados so no ambiente local. */
const SYNTHETIC_PASSWORD = 'Synthetic#Pass123';
const QUICK_ROLES: Role[] = ['SOC_ANALYST', 'SOC_MANAGER', 'AUDITOR', 'EMPLOYEE', 'BRANCH_MANAGER', 'IT_ADMIN'];

function roleReach(role: Role): string {
  const parts: string[] = [];
  if (can(role, 'soc.alerts')) parts.push('alertas e incidentes');
  else if (can(role, 'soc.metrics')) parts.push('painel do SOC (leitura)');
  parts.push('laboratório');
  if (can(role, 'dataprotection.audit')) parts.push('trilha de destokenização');
  else if (can(role, 'dataprotection.use')) parts.push('destokenização');
  return parts.join(' · ');
}

export default function LoginPage() {
  const session = useSession();
  const navigate = useNavigate();
  const [apiUrl, setApiUrl] = useState(initialApiUrl);
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const ids = { url: useId(), user: useId(), pass: useId(), urlHint: useId() };
  const urlValid = normalizeBaseUrl(apiUrl) !== null;
  const live = session.mode === 'LIVE' ? session.live : null;

  async function submit(event: FormEvent) {
    event.preventDefault();
    setError(null);
    setFormError(null);
    if (!urlValid) return setFormError('Informe uma URL http(s) válida para a API, sem usuário, senha ou parâmetros.');
    if (!username.trim() || !password) return setFormError('Informe usuário e senha.');
    setPending(true);
    try {
      await login(apiUrl, username.trim(), password);
      setPassword('');
      navigate('/soc');
    } catch (err) {
      setError(toApiError(err));
    } finally {
      setPending(false);
    }
  }

  const pick = (role: Role) => {
    setUsername(syntheticUsername(role));
    setPassword(SYNTHETIC_PASSWORD);
    setError(null);
    setFormError(null);
  };

  return (
    <>
      <header className="page-head page-head-soc">
        <div className="container">
          <div className="eyebrow">Acesso</div>
          <h1>Acesso à plataforma</h1>
          <p className="lead">
            A interface opera em dois modos. Sem autenticação, funciona no navegador com dados sintéticos. Conectada a um backend
            CoopShield, utiliza a API, com autenticação JWT, Kafka e MongoDB.
          </p>
        </div>
      </header>

      <div className="container login-grid">
        <section className="card login-card" aria-labelledby="live-title">
          <div className="login-card-head">
            <span className="mode-dot live" aria-hidden="true" />
            <h2 id="live-title">Ao vivo, na API</h2>
          </div>
          {live ? (
            <div className="grid" style={{ gap: '1rem' }}>
              <dl className="kv" style={{ margin: 0 }}>
                <dt>Usuário</dt>
                <dd className="mono">{live.me.username}</dd>
                <dt>Perfil</dt>
                <dd>{ROLE_LABEL[live.me.role]}</dd>
                <dt>API</dt>
                <dd className="mono">{describeBaseUrl(live.baseUrl)}</dd>
              </dl>
              <div className="toolbar" style={{ margin: 0 }}>
                <Link className="btn btn-primary btn-sm" to="/soc">
                  Abrir o painel do SOC <Icon name="arrow-right" />
                </Link>
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => void logout()}>
                  Sair e voltar à demonstração
                </button>
              </div>
            </div>
          ) : (
            <form className="login-form" onSubmit={submit} noValidate>
              <label className="field" htmlFor={ids.url}>
                <span>URL da API</span>
                <input
                  id={ids.url}
                  className="input mono"
                  value={apiUrl}
                  onChange={(e) => setApiUrl(e.target.value)}
                  placeholder="mesma origem (vazio) ou http://localhost:8080"
                  inputMode="url"
                  autoComplete="url"
                  spellCheck={false}
                  aria-invalid={!urlValid}
                  aria-describedby={ids.urlHint}
                />
                <span className="hint" id={ids.urlHint}>
                  Vazio = mesma origem (nginx do docker-compose faz o proxy de <code>/api/</code>). A URL fica salva neste navegador.
                </span>
              </label>
              <div className="login-row">
                <label className="field" htmlFor={ids.user}>
                  <span>Usuário</span>
                  <input id={ids.user} className="input" value={username} onChange={(e) => setUsername(e.target.value)} autoComplete="username" spellCheck={false} />
                </label>
                <label className="field" htmlFor={ids.pass}>
                  <span>Senha</span>
                  <input id={ids.pass} className="input" type="password" value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="current-password" />
                </label>
              </div>
              <fieldset className="quick-pick">
                <legend className="field-label">Preencher com um usuário sintético</legend>
                <div className="chips">
                  {QUICK_ROLES.map((role) => (
                    <button key={role} type="button" className="chip chip-btn" onClick={() => pick(role)}>
                      {ROLE_LABEL[role]}
                    </button>
                  ))}
                </div>
                <p className="hint">
                  Credenciais <strong>sintéticas e só locais</strong>, semeadas pelo backend no perfil de desenvolvimento e documentadas no
                  README do backend. Nunca existem em produção.
                </p>
              </fieldset>
              {formError && <Feedback tone="warn" message={formError} />}
              {error && (
                <ErrorState
                  compact
                  error={
                    error.kind === 'unauthorized'
                      ? new ApiError('unauthorized', 401, error.correlationId, { message: 'Usuário ou senha inválidos.' })
                      : error.kind === 'not_found'
                        ? new ApiError('not_found', 404, error.correlationId, {
                            message: `Nenhuma API CoopShield respondeu em ${describeBaseUrl(normalizeBaseUrl(apiUrl) ?? '')}. Suba o backend (docker compose) ou use a demonstração ao lado, que não precisa de login.`,
                          })
                        : error
                  }
                />
              )}
              {error?.kind === 'network' && (
                <p className="small muted" style={{ margin: 0 }}>
                  O backend está rodando em <code>{describeBaseUrl(normalizeBaseUrl(apiUrl) ?? '')}</code>? No site público (HTTPS), o
                  Chrome e o Edge permitem chamar <code>http://localhost</code>; o backend já libera essa origem no CORS. Outros
                  navegadores podem bloquear esse acesso.
                </p>
              )}
              <button type="submit" className="btn btn-primary" disabled={pending}>
                {pending ? 'Entrando…' : 'Entrar'}
              </button>
            </form>
          )}
        </section>

        <section className="card login-card" aria-labelledby="demo-title">
          <div className="login-card-head">
            <span className="mode-dot" aria-hidden="true" />
            <h2 id="demo-title">Demonstração, sem backend</h2>
          </div>
          <p className="small muted">
            Um motor local reproduz o backend: simulador, 15 regras de detecção, motor de risco, máquinas de estado de alertas e
            incidentes, playbooks simulados e destokenização com auditoria. Nada sai do navegador.
          </p>
          <fieldset className="role-pick" disabled={session.mode === 'LIVE'}>
            <legend className="field-label">Perfil simulado</legend>
            {QUICK_ROLES.map((role) => (
              <label key={role} className={`role-option${session.demoRole === role ? ' selected' : ''}`}>
                <input
                  type="radio"
                  name="demo-role"
                  value={role}
                  checked={session.demoRole === role}
                  onChange={() => {
                    setDemoRole(role);
                    setFeedback(`Perfil da demonstração: ${ROLE_LABEL[role]}.`);
                  }}
                />
                <span>
                  <strong>{ROLE_LABEL[role]}</strong> <span className="faint">· {ROLE_PERSONA[role]}</span>
                  <span className="small faint role-reach">{roleReach(role)}</span>
                </span>
              </label>
            ))}
          </fieldset>
          {session.mode === 'LIVE' && <p className="small faint">Saia da sessão ao vivo para trocar o perfil da demonstração.</p>}
          <Feedback message={feedback} />
          <div className="toolbar" style={{ margin: 0 }}>
            <Link className="btn btn-ghost btn-sm" to="/soc">
              Explorar o SOC
            </Link>
            <button
              type="button"
              className="btn btn-ghost btn-sm"
              onClick={() => {
                resetDemo();
                setFeedback('Dados da demonstração restaurados ao histórico inicial.');
              }}
            >
              Restaurar dados da demonstração
            </button>
          </div>
        </section>
      </div>

      <section className="container" style={{ padding: '2.5rem 0 5rem' }}>
        <div className="table-wrap">
          <table>
            <caption className="sr-only">Diferenças entre os modos</caption>
            <thead>
              <tr>
                <th />
                <th>Demonstração</th>
                <th>Ao vivo</th>
              </tr>
            </thead>
            <tbody>
              <tr>
                <th scope="row">Dados</th>
                <td>Sintéticos, gerados no navegador</td>
                <td>Sintéticos, persistidos no MongoDB</td>
              </tr>
              <tr>
                <th scope="row">Pipeline</th>
                <td>Motor local que espelha as regras e o risco do backend</td>
                <td>Kafka → detecção → risco → alertas</td>
              </tr>
              <tr>
                <th scope="row">Identidade</th>
                <td>Perfil escolhido acima, sem senha</td>
                <td>JWT com refresh token; access token só em memória</td>
              </tr>
              <tr>
                <th scope="row">Requisitos</th>
                <td>Nenhum (funciona no GitHub Pages)</td>
                <td>
                  <code>docker compose up</code> e um usuário válido
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
    </>
  );
}
