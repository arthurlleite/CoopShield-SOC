import { useMemo, useState } from 'react';
import { formatBytes, formatDate, formatTime } from '../lib/format';
import type { LogRecord } from '../lib/report';
import { Icon } from './Icon';

const PAGE = 25;

const SOURCE_LABEL: Record<LogRecord['sourceType'], string> = {
  FIREWALL: 'Firewall',
  AUTHENTICATION: 'Autenticação',
  NETWORK_FLOW: 'Fluxo de rede',
  DHCP: 'DHCP',
};

const OUTCOME: Record<LogRecord['outcome'], string> = { SUCCESS: 'Sucesso', FAILURE: 'Falha', UNKNOWN: '—' };

const endpoint = (ip: string | null, port: number | null) => (ip ? (port != null ? `${ip}:${port}` : ip) : '—');

/**
 * Explorador dos eventos normalizados: data, hora, local, pessoa, ID, MAC, IP, porta,
 * protocolo, VLAN e bytes, com busca livre e filtros.
 */
export function EventsTable({ records }: { records: LogRecord[] }) {
  const [query, setQuery] = useState('');
  const [source, setSource] = useState<'ALL' | LogRecord['sourceType']>('ALL');
  const [outcome, setOutcome] = useState<'ALL' | LogRecord['outcome']>('ALL');
  const [page, setPage] = useState(0);

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return records.filter((r) => {
      if (source !== 'ALL' && r.sourceType !== source) return false;
      if (outcome !== 'ALL' && r.outcome !== outcome) return false;
      if (!q) return true;
      return [r.userName, r.userId, r.sourceIp, r.destinationIp, r.sourceMac, r.hostName, r.action, r.geo?.city, r.sessionId, r.message, `vlan ${r.vlanId}`]
        .filter(Boolean)
        .some((v) => String(v).toLowerCase().includes(q));
    });
  }, [records, query, source, outcome]);

  const pages = Math.max(1, Math.ceil(filtered.length / PAGE));
  const current = Math.min(page, pages - 1);
  const rows = filtered.slice(current * PAGE, current * PAGE + PAGE);

  return (
    <div>
      <div className="toolbar">
        <input
          className="input"
          type="search"
          placeholder="Buscar por usuário, IP, MAC, host, cidade, sessão…"
          aria-label="Buscar eventos"
          value={query}
          onChange={(e) => {
            setQuery(e.target.value);
            setPage(0);
          }}
          style={{ flex: '1 1 260px' }}
        />
        <select className="select" aria-label="Fonte" value={source} onChange={(e) => (setSource(e.target.value as typeof source), setPage(0))}>
          <option value="ALL">Todas as fontes</option>
          {Object.entries(SOURCE_LABEL).map(([k, v]) => (
            <option key={k} value={k}>
              {v}
            </option>
          ))}
        </select>
        <select className="select" aria-label="Resultado" value={outcome} onChange={(e) => (setOutcome(e.target.value as typeof outcome), setPage(0))}>
          <option value="ALL">Qualquer resultado</option>
          <option value="SUCCESS">Sucesso</option>
          <option value="FAILURE">Falha / negado</option>
        </select>
        <span className="small faint" aria-live="polite">
          {filtered.length.toLocaleString('pt-BR')} de {records.length.toLocaleString('pt-BR')} eventos
        </span>
      </div>
      <div className="table-wrap" style={{ maxHeight: '70vh' }}>
        <table>
          <thead>
            <tr>
              <th>Data</th>
              <th>Hora</th>
              <th>Fonte</th>
              <th>Ação</th>
              <th>Resultado</th>
              <th>Pessoa</th>
              <th>ID</th>
              <th>Origem (IP:porta)</th>
              <th>MAC</th>
              <th>Destino (IP:porta)</th>
              <th>Protocolo</th>
              <th>VLAN</th>
              <th>Local</th>
              <th className="num">Bytes</th>
              <th>Evidência</th>
            </tr>
          </thead>
          <tbody>
            {rows.map((r) => (
              <tr key={`${r.sourceName}:${r.lineNumber}`}>
                <td className="nowrap">{formatDate(r.timestamp)}</td>
                <td className="nowrap mono">{formatTime(r.timestamp)}</td>
                <td className="nowrap">{SOURCE_LABEL[r.sourceType]}</td>
                <td className="mono nowrap">{r.action}</td>
                <td className="nowrap" style={{ color: r.outcome === 'FAILURE' ? 'var(--status-serious)' : undefined }}>
                  {OUTCOME[r.outcome]}
                </td>
                <td className="nowrap">{r.userName ?? '—'}</td>
                <td className="mono nowrap">{r.userId ?? '—'}</td>
                <td className="mono nowrap">{endpoint(r.sourceIp, r.sourcePort)}</td>
                <td className="mono nowrap">{r.sourceMac ?? '—'}</td>
                <td className="mono nowrap">{endpoint(r.destinationIp, r.destinationPort)}</td>
                <td className="mono nowrap">
                  {(r.transport ?? '—').toUpperCase()}
                  {r.tcpFlags ? ` ${r.tcpFlags}` : ''}
                </td>
                <td className="num">{r.vlanId ?? '—'}</td>
                <td className="nowrap">{r.geo ? `${r.geo.city}/${r.geo.countryIso}` : '—'}</td>
                <td className="num nowrap">{r.bytesOut != null ? formatBytes(r.bytesOut) : '—'}</td>
                <td className="mono faint nowrap">
                  {r.sourceName}:{r.lineNumber}
                </td>
              </tr>
            ))}
            {rows.length === 0 && (
              <tr>
                <td colSpan={15} className="faint" style={{ textAlign: 'center', padding: '2rem' }}>
                  Nenhum evento corresponde aos filtros.
                </td>
              </tr>
            )}
          </tbody>
        </table>
      </div>
      <div className="toolbar" style={{ justifyContent: 'flex-end', marginTop: '0.75rem' }}>
        <button className="btn btn-ghost" disabled={current === 0} onClick={() => setPage(current - 1)}>
          <Icon name="arrow-left" /> Anterior
        </button>
        <span className="small muted">
          Página {current + 1} de {pages}
        </span>
        <button className="btn btn-ghost" disabled={current >= pages - 1} onClick={() => setPage(current + 1)}>
          Próxima <Icon name="arrow-right" />
        </button>
      </div>
    </div>
  );
}
