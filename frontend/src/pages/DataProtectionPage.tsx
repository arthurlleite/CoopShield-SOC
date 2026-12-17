import { useEffect, useId, useState, type CSSProperties } from 'react';
import { useSearchParams } from 'react-router-dom';
import { CopyText, EmptyState, ErrorState, Feedback, LoadingBlock, PageHead, RequireCapability } from '../components/soc';
import { UUID_RE, type ApiError } from '../lib/api/client';
import type { ClassifyResponse, DataClassification, DetokenizeResponse } from '../lib/api/types';
import { JUSTIFICATION_MAX, JUSTIFICATION_MIN, parseFieldLines, tokenType } from '../lib/dataProtection';
import { formatDateTime } from '../lib/format';
import { useGateway, type DataGateway } from '../lib/gateway';
import { effectiveRole, useSession } from '../lib/session';
import { CLASSIFICATION_LEVEL_META, DATA_TYPE_LABEL, DENIAL_LABEL, ROLE_LABEL } from '../lib/socFormat';
import { can, rolesFor } from '../lib/socModel';
import { toApiError, useResource } from '../lib/useResource';
import { Icon } from '../components/Icon';

/** Evento sintetico de exemplo: e-mail em example.com, cartao de teste documentado, telefone ficticio 555. */
const SAMPLE_FIELDS = [
  'eventType: data.access.sensitive.exposure',
  'actor.userId: synthetic-branch-manager-01',
  'metadata.customerEmail: cliente.4f2a91c0@example.com',
  'metadata.cardNumber: 4111 1111 1111 1111',
  'metadata.telefoneContato: (11) 5555-0123',
  'metadata.nomeCliente: Cliente Sintético Exemplo',
  'metadata.agencia: 0001',
  'network.sourceIp: 203.0.113.42',
  'metadata.contatoAlternativo: suporte.demo@example.org',
  'metadata.recordCount: 5000',
].join('\n');

export default function DataProtectionPage() {
  return (
    <>
      <PageHead
        eyebrow="LGPD"
        title="Proteção de dados"
        lead="Campos sensíveis são classificados e tokenizados antes de chegar ao Kafka e ao MongoDB. Ver o valor original exige perfil autorizado e justificativa, e toda tentativa fica na trilha de auditoria."
      />
      <div className="container soc-page grid" style={{ gap: '1.5rem' }}>
        <RequireCapability capability="dataprotection.use" what="A proteção de dados">
          <DataProtection />
        </RequireCapability>
      </div>
    </>
  );
}

function ClassificationBadge({ level }: { level: DataClassification }) {
  const meta = CLASSIFICATION_LEVEL_META[level];
  return (
    <span className="level" style={{ '--level-color': meta.color } as CSSProperties}>
      <span className="level-icon" aria-hidden="true">
        <Icon name={meta.icon} />
      </span>
      {meta.label}
    </span>
  );
}

function DataProtection() {
  const gateway = useGateway();
  const session = useSession();
  const canAudit = can(effectiveRole(session), 'dataprotection.audit');
  const [auditVersion, setAuditVersion] = useState(0);
  return (
    <>
      <ClassifyPanel gateway={gateway} />
      <DetokenizePanel gateway={gateway} onAttempt={() => setAuditVersion((v) => v + 1)} />
      {canAudit ? (
        <AuditTrail gateway={gateway} version={auditVersion} />
      ) : (
        <section className="card">
          <h2 className="panel-h">Trilha de destokenização</h2>
          <p className="small muted" style={{ margin: 0 }}>
            <span aria-hidden="true">⊘ </span>
            Sem permissão para este perfil: a trilha é lida por {rolesFor('dataprotection.audit').map((r) => ROLE_LABEL[r]).join(' e ')}. Sua
            tentativa, concedida ou negada, é registrada mesmo assim.
          </p>
        </section>
      )}
    </>
  );
}

function ClassifyPanel({ gateway }: { gateway: DataGateway }) {
  const [text, setText] = useState(SAMPLE_FIELDS);
  const [result, setResult] = useState<ClassifyResponse | null>(null);
  const [error, setError] = useState<ApiError | null>(null);
  const [busy, setBusy] = useState(false);
  const fieldsId = useId();
  const fields = parseFieldLines(text);
  const count = Object.keys(fields).length;

  async function classify() {
    setBusy(true);
    setError(null);
    try {
      setResult(await gateway.classify(parseFieldLines(text)));
    } catch (err) {
      setError(toApiError(err));
    } finally {
      setBusy(false);
    }
  }

  useEffect(() => {
    // oxlint-disable-next-line react/set-state-in-effect -- classifica o exemplo inicial pela API ou pelo modo demonstracao
    void classify();
    // Classifica o exemplo ao abrir a pagina (e ao trocar de modo).
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [gateway]);

  return (
    <section className="card" aria-labelledby="classify-title">
      <div className="panel-title">
        <h2 id="classify-title">1. Pré-visualizar a classificação</h2>
        <span className="small faint">Mesmo classificador do pipeline: nome do campo primeiro, depois o formato do valor</span>
      </div>
      <div className="dp-classify">
        <div className="field">
          <label className="field-label" htmlFor={fieldsId}>
            Campos do evento, um por linha (<code>caminho: valor</code>)
          </label>
          <textarea id={fieldsId} className="textarea mono dp-fields" value={text} onChange={(e) => setText(e.target.value)} spellCheck={false} rows={11} />
          <div className="action-row">
            <button type="button" className="btn btn-primary btn-sm" disabled={busy || count === 0 || count > 100} onClick={() => void classify()}>
              {busy ? 'Classificando…' : 'Classificar'}
            </button>
            <button type="button" className="btn btn-ghost btn-sm" onClick={() => setText(SAMPLE_FIELDS)}>
              Restaurar exemplo
            </button>
            <span className="counter">{count}/100 campos</span>
          </div>
          <p className="hint">Use apenas dados fictícios: e-mails em example.com, o cartão de teste 4111 1111 1111 1111 e telefones 5555.</p>
        </div>
        <div className="dp-result" aria-live="polite">
          {error && <ErrorState compact error={error} onRetry={() => void classify()} />}
          {!result && !error && <LoadingBlock lines={5} />}
          {result && (
            <>
              <div className="dp-level">
                <span className="small faint">Classificação do evento</span>
                <ClassificationBadge level={result.dataClassification} />
                <span className="small faint">
                  {result.sensitiveFields.length} campo{result.sensitiveFields.length === 1 ? '' : 's'} sensíve{result.sensitiveFields.length === 1 ? 'l' : 'is'}
                </span>
              </div>
              {result.sensitiveFields.length === 0 ? (
                <EmptyState icon="circle-check" title="Nenhum campo sensível encontrado." />
              ) : (
                <div className="table-wrap">
                  <table>
                    <thead>
                      <tr>
                        <th>Campo e regra</th>
                        <th>Tipo</th>
                        <th>Nível</th>
                        <th>Mascarado</th>
                      </tr>
                    </thead>
                    <tbody>
                      {result.sensitiveFields.map((f) => (
                        <tr key={f.path}>
                          <td className="small">
                            <span className="mono">{f.path}</span>
                            <div className="faint mono" title={f.detectedBy === 'FIELD_NAME' ? 'Reconhecido pelo nome do campo' : 'Reconhecido pelo formato do valor'}>
                              {f.rule}
                            </div>
                          </td>
                          <td className="small">{DATA_TYPE_LABEL[f.type]}</td>
                          <td>
                            <ClassificationBadge level={f.classification} />
                          </td>
                          <td className="mono small nowrap">{f.maskedValue}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </>
          )}
        </div>
      </div>
    </section>
  );
}

function DetokenizePanel({ gateway, onAttempt }: { gateway: DataGateway; onAttempt: () => void }) {
  const [params] = useSearchParams();
  const [token, setToken] = useState(params.get('token') ?? '');
  const [justification, setJustification] = useState('');
  const [correlationId, setCorrelationId] = useState(params.get('correlationId') ?? '');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);
  const [granted, setGranted] = useState<DetokenizeResponse | null>(null);
  const [revealed, setRevealed] = useState(false);
  const known = useResource(() => gateway.knownTokens(), [gateway]);
  const ids = { token: useId(), just: useId(), corr: useId(), tokenHint: useId(), justHint: useId() };
  const trimmedLength = justification.trim().length;
  const justificationOk = trimmedLength >= JUSTIFICATION_MIN && trimmedLength <= JUSTIFICATION_MAX;
  const tokenKind = tokenType(token.trim());
  const correlationOk = correlationId.trim() === '' || UUID_RE.test(correlationId.trim());

  useEffect(() => {
    // oxlint-disable-next-line react/set-state-in-effect -- preenche o token com o primeiro valor carregado da API
    if (!token && known.data && known.data.length > 0) setToken(known.data[0].token);
  }, [known.data, token]);

  async function submit() {
    setBusy(true);
    setError(null);
    setGranted(null);
    setRevealed(false);
    try {
      const response = await gateway.detokenize({ token: token.trim(), justification: justification.trim(), correlationId: correlationId.trim() || undefined });
      setGranted(response);
      setRevealed(true);
    } catch (err) {
      setError(toApiError(err));
    } finally {
      setBusy(false);
      onAttempt();
    }
  }

  return (
    <section className="card" aria-labelledby="detok-title">
      <div className="panel-title">
        <h2 id="detok-title">2. Solicitar destokenização</h2>
        <span className="small faint">Perfil autorizado + justificativa de {JUSTIFICATION_MIN} a {JUSTIFICATION_MAX} caracteres · limite de 30 por hora</span>
      </div>
      <form
        className="dp-detok"
        onSubmit={(e) => {
          e.preventDefault();
          void submit();
        }}
      >
        <div className="grid" style={{ gap: '0.9rem' }}>
          <label className="field" htmlFor={ids.token}>
            <span>Token</span>
            <input
              id={ids.token}
              className="input mono"
              value={token}
              onChange={(e) => setToken(e.target.value)}
              placeholder="tok_email_…"
              spellCheck={false}
              aria-describedby={ids.tokenHint}
              list={known.data && known.data.length > 0 ? `${ids.token}-list` : undefined}
            />
            <span className="hint" id={ids.tokenHint}>
              {tokenKind ? `Formato válido · tipo ${DATA_TYPE_LABEL[tokenKind]}` : 'Formato tok_<tipo>_<32 caracteres>.'}{' '}
              {gateway.mode === 'DEMO'
                ? 'Os tokens da demonstração vêm dos eventos do cenário "Dado sensível exposto" (rode-o no laboratório para gerar mais).'
                : 'No modo ao vivo, use um token de um evento persistido (cenário "Dado sensível exposto").'}
            </span>
            {known.data && known.data.length > 0 && (
              <datalist id={`${ids.token}-list`}>
                {known.data.map((t) => (
                  <option key={t.token} value={t.token}>
                    {DATA_TYPE_LABEL[t.type as keyof typeof DATA_TYPE_LABEL] ?? t.type}
                  </option>
                ))}
              </datalist>
            )}
          </label>
          {known.data && known.data.length > 0 && (
            <div className="chips" aria-label="Tokens disponíveis na demonstração">
              {known.data.slice(0, 6).map((t) => (
                <button key={t.token} type="button" className="chip chip-btn" aria-pressed={token === t.token} onClick={() => setToken(t.token)}>
                  {t.token.slice(0, 18)}…
                </button>
              ))}
            </div>
          )}
          <label className="field" htmlFor={ids.just}>
            <span>Justificativa</span>
            <textarea
              id={ids.just}
              className="textarea"
              value={justification}
              maxLength={JUSTIFICATION_MAX + 50}
              onChange={(e) => setJustification(e.target.value)}
              placeholder="Ex.: confirmar com o titular o e-mail usado no incidente de exposição da unidade 002."
              aria-describedby={ids.justHint}
              aria-invalid={justification.length > 0 && !justificationOk}
            />
            <span className="hint" id={ids.justHint}>
              <span className={`counter${justificationOk ? ' ok' : ''}`}>
                {justificationOk ? <Icon name="check" /> : '·'} {trimmedLength}/{JUSTIFICATION_MIN}+ caracteres
              </span>{' '}
              A justificativa fica registrada na trilha, nunca o valor revelado.
            </span>
          </label>
          <label className="field" htmlFor={ids.corr}>
            <span>Correlation id do caso (opcional)</span>
            <input id={ids.corr} className="input mono" value={correlationId} onChange={(e) => setCorrelationId(e.target.value)} placeholder="UUID do incidente ou execução" aria-invalid={!correlationOk} spellCheck={false} />
          </label>
          <div className="action-row">
            <button type="submit" className="btn btn-primary btn-sm" disabled={busy || !token.trim()}>
              {busy ? 'Solicitando…' : 'Solicitar valor original'}
            </button>
            {!justificationOk && <span className="small faint">O backend recusa (e audita) justificativas fora da política.</span>}
          </div>
        </div>
        <div className="dp-outcome" aria-live="polite">
          {error && (
            <>
              <ErrorState compact error={error} />
              {error.code && (
                <p className="small faint" style={{ margin: 0 }}>
                  Motivo registrado: {DENIAL_LABEL[error.code.toUpperCase() as keyof typeof DENIAL_LABEL] ?? error.code}.
                </p>
              )}
            </>
          )}
          {granted && (
            <div className="reveal-card">
              <span className="small faint">Valor original · {DATA_TYPE_LABEL[granted.type]}</span>
              <code className="reveal-value">{revealed ? granted.value : granted.maskedValue}</code>
              <div className="action-row">
                <button type="button" className="btn btn-ghost btn-sm" onClick={() => setRevealed((v) => !v)}>
                  {revealed ? 'Ocultar' : 'Mostrar'}
                </button>
                <span className="small faint">mascarado: {granted.maskedValue}</span>
              </div>
              <span className="small faint">
                Concedido em {formatDateTime(granted.grantedAt)} · requestId <CopyText value={granted.requestId} label={granted.requestId.slice(0, 8)} />
              </span>
            </div>
          )}
          {!error && !granted && <EmptyState icon="key" title="Nenhuma solicitação ainda." />}
          <Feedback tone="warn" message={granted ? 'Valor sintético exibido só nesta tela; a resposta não é armazenada (Cache-Control: no-store).' : null} />
        </div>
      </form>
    </section>
  );
}

function AuditTrail({ gateway, version }: { gateway: DataGateway; version: number }) {
  const trail = useResource(() => gateway.detokenizations(50), [gateway, version]);
  return (
    <section className="card" aria-labelledby="trail-title">
      <div className="panel-title">
        <h2 id="trail-title">3. Trilha de destokenização</h2>
        <span className="small faint">Toda tentativa, concedida ou negada. O valor revelado nunca entra na trilha.</span>
      </div>
      {trail.status === 'loading' ? (
        <LoadingBlock lines={4} />
      ) : !trail.data ? (
        <ErrorState error={trail.error!} onRetry={trail.reload} />
      ) : trail.data.length === 0 ? (
        <EmptyState title="Nenhuma solicitação registrada." />
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Quando</th>
                <th>Quem</th>
                <th>Token</th>
                <th>Resultado</th>
                <th>Justificativa</th>
              </tr>
            </thead>
            <tbody>
              {trail.data.map((r) => (
                <tr key={r.requestId}>
                  <td className="nowrap small">{formatDateTime(r.requestedAt)}</td>
                  <td className="small">
                    <span className="mono">{r.actor}</span>
                    <div className="faint">{ROLE_LABEL[r.actorRole as keyof typeof ROLE_LABEL] ?? r.actorRole}</div>
                  </td>
                  <td className="small">
                    <span className="mono">{r.token.length > 22 ? `${r.token.slice(0, 22)}…` : r.token}</span>
                    <div className="faint">{r.tokenType ? DATA_TYPE_LABEL[r.tokenType] : '—'}</div>
                  </td>
                  <td className="nowrap small">
                    {r.outcome === 'GRANTED' ? (
                      <span className="outcome-tag ok">
                        <Icon name="check" /> Concedida
                      </span>
                    ) : (
                      <span className="outcome-tag fail">
                        <Icon name="x" /> Negada{r.reason ? ` · ${DENIAL_LABEL[r.reason]}` : ''}
                      </span>
                    )}
                  </td>
                  <td className="small muted" style={{ minWidth: 220 }}>
                    {r.justification ?? '—'}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}
