import { KRI_STATUS, LEVELS, formatShortTime, levelFromScore, minutesOfDay, phaseShort } from '../lib/format';
import type { Finding, Kri, RiskLevel, TimelineEntry } from '../lib/report';
import { Icon } from './Icon';
import { KriBadge } from './ui';
import { useTooltip } from './useTooltip';

const LIKELIHOOD = ['Rara', 'Improvável', 'Possível', 'Provável', 'Quase certa'];
const IMPACT = ['Insignif.', 'Menor', 'Moderado', 'Maior', 'Severo'];

/** Matriz 5x5 probabilidade x impacto. Celula colorida pela faixa de risco, com rotulo e contagem. */
export function RiskMatrix({ findings }: { findings: Finding[] }) {
  const tip = useTooltip();
  const cells = new Map<string, Finding[]>();
  for (const f of findings) {
    const key = `${f.likelihood}-${f.impact}`;
    cells.set(key, [...(cells.get(key) ?? []), f]);
  }
  return (
    <figure style={{ margin: 0 }}>
      <div className="matrix" role="table" aria-label="Matriz de risco: probabilidade nas linhas, impacto nas colunas">
        {[5, 4, 3, 2, 1].map((p) => (
          <MatrixRow key={p} p={p} cells={cells} tip={tip} />
        ))}
        <div />
        {IMPACT.map((label, i) => (
          <div key={label} className="matrix-axis" style={{ paddingTop: 4, textAlign: 'center' }}>
            {i + 1}
            <span className="faint" style={{ fontSize: "0.62rem", overflow: "hidden", textOverflow: "ellipsis", maxWidth: "100%" }}>
              {label}
            </span>
          </div>
        ))}
      </div>
      <figcaption className="small faint" style={{ marginTop: '0.75rem', display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: '0.5rem' }}>
        <span>↑ Probabilidade · Impacto →</span>
        <span className="legend">
          {(['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'] as RiskLevel[]).map((l) => (
            <span key={l}>
              <span style={{ color: LEVELS[l].color }} aria-hidden="true">
                <Icon name={LEVELS[l].icon} />
              </span>
              {LEVELS[l].label}
            </span>
          ))}
        </span>
      </figcaption>
      {tip.node}
    </figure>
  );
}

function MatrixRow({ p, cells, tip }: { p: number; cells: Map<string, Finding[]>; tip: ReturnType<typeof useTooltip> }) {
  return (
    <>
      <div className="matrix-axis" style={{ paddingRight: 6, justifyItems: 'end' }} title={LIKELIHOOD[p - 1]}>
        {p}
      </div>
      {[1, 2, 3, 4, 5].map((i) => {
        const items = cells.get(`${p}-${i}`) ?? [];
        const level = levelFromScore(p * i);
        const color = LEVELS[level].color;
        const has = items.length > 0;
        return (
          <div
            key={i}
            role="cell"
            className={`matrix-cell${has ? ' has' : ''}`}
            aria-label={`P${p} × I${i} = ${p * i} (${LEVELS[level].label}): ${items.length} achado(s)`}
            style={{
              background: `color-mix(in srgb, ${color} ${has ? 70 : 14}%, var(--surface))`,
              color: has ? '#fff' : 'var(--text-3)',
            }}
            onMouseMove={
              has
                ? (e) =>
                    tip.show(
                      e,
                      <>
                        <strong>
                          P{p} × I{i} = {p * i} · {LEVELS[level].label}
                        </strong>
                        {items.map((f) => (
                          <div key={f.id} className="small">
                            {f.id} {f.title}
                          </div>
                        ))}
                      </>,
                    )
                : undefined
            }
            onMouseLeave={tip.hide}
          >
            {has ? items.length : <span style={{ fontSize: '0.7rem', fontWeight: 500 }}>{p * i}</span>}
          </div>
        );
      })}
    </>
  );
}

/** Barra de bullet: zonas verde/ambar/vermelho + marcador do valor. */
function Bullet({ kri }: { kri: Kri }) {
  const { amberThreshold: amber, redThreshold: red, value, higherIsWorse } = kri;
  const max = higherIsWorse ? Math.max(value, red * 1.6, amber * 2) : 100;
  const min = higherIsWorse ? 0 : Math.min(value, red) - (100 - Math.min(value, red)) * 0.6;
  const pos = (v: number) => `${Math.max(0, Math.min(100, ((v - min) / (max - min)) * 100))}%`;
  const zone = (from: number, to: number, color: string) => (
    <div
      className="bullet-zone"
      style={{
        left: pos(Math.min(from, to)),
        width: `calc(${pos(Math.max(from, to))} - ${pos(Math.min(from, to))})`,
        background: `color-mix(in srgb, ${color} 45%, transparent)`,
      }}
    />
  );
  return (
    <div className="bullet" aria-hidden="true">
      {higherIsWorse ? (
        <>
          {zone(min, amber, 'var(--status-good)')}
          {zone(amber, red, 'var(--status-warning)')}
          {zone(red, max, 'var(--status-critical)')}
        </>
      ) : (
        <>
          {zone(min, red, 'var(--status-critical)')}
          {zone(red, amber, 'var(--status-warning)')}
          {zone(amber, max, 'var(--status-good)')}
        </>
      )}
      <div className="bullet-marker" style={{ left: pos(value) }} />
    </div>
  );
}

export function KriCard({ kri }: { kri: Kri }) {
  const unit = kri.unit === '%' ? '%' : ` ${kri.unit}`;
  const op = kri.higherIsWorse ? '≥' : '≤';
  return (
    <article className="card kri card-hover" style={{ borderTop: `2px solid ${KRI_STATUS[kri.status].color}` }}>
      <div className="kri-top">
        <div>
          <div className="mono small faint">{kri.id}</div>
          <h3 style={{ margin: '0.2rem 0 0', fontSize: '1rem' }}>{kri.name}</h3>
        </div>
        <KriBadge status={kri.status} />
      </div>
      <div className="kri-value">
        {kri.value.toLocaleString('pt-BR', { maximumFractionDigits: 2 })}
        <span className="kri-unit">{unit.trim() === '%' ? '%' : unit}</span>
      </div>
      <Bullet kri={kri} />
      <div className="small faint" style={{ display: 'flex', justifyContent: 'space-between', gap: '0.5rem' }}>
        <span>
          Âmbar {op} {kri.amberThreshold.toLocaleString('pt-BR')} · Vermelho {op} {kri.redThreshold.toLocaleString('pt-BR')}
        </span>
      </div>
      <p className="small muted" style={{ margin: 0 }}>
        {kri.description}
      </p>
      <div className="chip" style={{ alignSelf: 'flex-start' }}>
        {kri.isoControl}
      </div>
    </article>
  );
}

/** Barras horizontais de uma unica serie (uma cor), com valor direto. */
export function BarList({
  data,
  format = (v) => v.toLocaleString('pt-BR'),
  color = 'var(--series-1)',
  max: maxOverride,
}: {
  data: { key: string; value: number; note?: string }[];
  format?: (v: number) => string;
  color?: string;
  max?: number;
}) {
  const tip = useTooltip();
  const max = maxOverride ?? Math.max(...data.map((d) => d.value), 1);
  return (
    <div className="bar-list">
      {data.map((d) => (
        <div
          key={d.key}
          className="bar-row"
          onMouseMove={(e) =>
            tip.show(
              e,
              <>
                <strong>{d.key}</strong>
                {format(d.value)}
                {d.note && <div className="faint small">{d.note}</div>}
              </>,
            )
          }
          onMouseLeave={tip.hide}
        >
          <span className="bar-label" title={d.key}>
            {d.key}
          </span>
          <div className="bar-track">
            <div className="bar-fill" style={{ width: `${Math.max(1.5, (d.value / max) * 100)}%`, background: color }} />
          </div>
          <span className="bar-value">{format(d.value)}</span>
        </div>
      ))}
      {tip.node}
    </div>
  );
}

const LEVEL_SHAPES: Record<RiskLevel, (x: number, y: number) => string> = {
  CRITICAL: (x, y) => `M${x} ${y - 7}L${x + 7} ${y}L${x} ${y + 7}L${x - 7} ${y}Z`,
  HIGH: (x, y) => `M${x} ${y - 7}L${x + 7} ${y + 5}L${x - 7} ${y + 5}Z`,
  MEDIUM: (x, y) => `M${x - 5} ${y}a5 5 0 1 0 10 0a5 5 0 1 0 -10 0`,
  LOW: (x, y) => `M${x - 6} ${y - 5}L${x + 6} ${y - 5}L${x} ${y + 6}Z`,
};

/**
 * Linha do tempo de 24h: uma faixa por fase da Kill Chain, cada achado como marca
 * (forma + cor pelo nivel) no instante em que comecou. Hover mostra o detalhe.
 */
export function TimelineChart({ entries }: { entries: TimelineEntry[] }) {
  const tip = useTooltip();
  const starts = entries.filter((e) => /^In[ií]cio\b/.test(e.summary));
  const phases = [...new Set(starts.map((e) => phaseShort(e.killChainPhase)))];
  const order = ['Reconhecimento', 'Entrega', 'Exploração', 'Instalação', 'Ações no objetivo', 'Transversal'];
  phases.sort((a, b) => order.indexOf(a) - order.indexOf(b));
  const W = 960;
  const left = 150;
  const right = 20;
  const rowH = 44;
  const top = 10;
  const H = top + phases.length * rowH + 34;
  const x = (min: number) => left + (min / 1440) * (W - left - right);
  return (
    <figure style={{ margin: 0 }}>
      <div style={{ overflowX: 'auto' }}>
        <svg className="timeline-svg" viewBox={`0 0 ${W} ${H}`} style={{ width: '100%', minWidth: 640 }} role="img" aria-label="Linha do tempo dos achados ao longo do dia, agrupados por fase da Kill Chain">
          {[0, 3, 6, 9, 12, 15, 18, 21, 24].map((h) => (
            <g key={h}>
              <line x1={x(h * 60)} x2={x(h * 60)} y1={top} y2={H - 26} stroke="var(--grid)" strokeWidth={1} />
              <text x={x(h * 60)} y={H - 10} textAnchor="middle">
                {String(h).padStart(2, '0')}h
              </text>
            </g>
          ))}
          <rect x={x(20 * 60)} y={top} width={x(24 * 60) - x(20 * 60)} height={H - 36 - top} fill="rgba(152,135,239,0.07)" />
          <rect x={x(0)} y={top} width={x(7 * 60) - x(0)} height={H - 36 - top} fill="rgba(152,135,239,0.07)" />
          <text x={x(3.5 * 60)} y={top + 12} textAnchor="middle" style={{ fill: 'var(--text-3)' }}>
            fora do expediente
          </text>
          {phases.map((phase, i) => {
            const y = top + i * rowH + rowH / 2 + 8;
            return (
              <g key={phase}>
                <line x1={left} x2={W - right} y1={y} y2={y} stroke="var(--axis)" strokeWidth={1} strokeDasharray="2 4" />
                <text x={left - 12} y={y + 4} textAnchor="end" style={{ fill: 'var(--text)', fontSize: 12 }}>
                  {phase}
                </text>
                {starts
                  .filter((e) => phaseShort(e.killChainPhase) === phase)
                  .map((e) => {
                    const cx = x(minutesOfDay(e.timestamp));
                    return (
                      <g
                        key={e.findingId + e.timestamp}
                        onMouseMove={(ev) =>
                          tip.show(
                            ev,
                            <>
                              <strong>
                                {e.findingId} · {formatShortTime(e.timestamp)}
                              </strong>
                              {e.summary.replace(/^In[ií]cio:\s*/, '')}
                              <div className="faint small">
                                <Icon name={LEVELS[e.level].icon} /> {LEVELS[e.level].label}
                              </div>
                            </>,
                          )
                        }
                        onMouseLeave={tip.hide}
                        style={{ cursor: 'default' }}
                      >
                        <circle cx={cx} cy={y} r={14} fill="transparent" />
                        <path d={LEVEL_SHAPES[e.level](cx, y)} fill={LEVELS[e.level].color} stroke="var(--surface)" strokeWidth={2} />
                      </g>
                    );
                  })}
              </g>
            );
          })}
        </svg>
      </div>
      <figcaption className="legend" style={{ marginTop: '0.5rem' }}>
        {(['CRITICAL', 'HIGH', 'MEDIUM', 'LOW'] as RiskLevel[])
          .filter((l) => starts.some((e) => e.level === l))
          .map((l) => (
            <span key={l}>
              <svg width="16" height="16" viewBox="-8 -8 16 16" aria-hidden="true">
                <path d={LEVEL_SHAPES[l](0, 0)} fill={LEVELS[l].color} />
              </svg>
              {LEVELS[l].label}
            </span>
          ))}
        <span className="faint">Horário de Brasília · faixa lilás = fora do expediente (antes das 07h e após as 20h)</span>
      </figcaption>
      {tip.node}
    </figure>
  );
}
