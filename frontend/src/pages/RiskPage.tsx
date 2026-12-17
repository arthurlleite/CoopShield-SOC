import { KriCard, RiskMatrix } from '../components/charts';
import { LevelBadge, Reveal, SectionHead } from '../components/ui';
import { FRAMEWORKS, RISK_REGISTER, blob } from '../data/site';
import { LEVELS, levelFromScore } from '../lib/format';
import { useReport, type RiskLevel } from '../lib/report';
import { Icon } from '../components/Icon';

const DOCS = [
  ['Registro de riscos e cenários de incidente', 'docs/grc/risk-register.md'],
  ['Catálogo de KRIs', 'docs/grc/kri-catalog.md'],
  ['Mapeamento ISO 27001 / 27002 / 27032', 'docs/grc/iso-mapping.md'],
  ['Programa de auditoria periódica', 'docs/grc/audit-program.md'],
  ['Arquitetura de rede de referência', 'docs/grc/network-architecture.md'],
  ['Contexto regulatório (CMN 4.893/2021, LGPD)', 'docs/grc/regulatory-context.md'],
];

export function RiskPage() {
  const state = useReport();
  const report = state.status === 'ready' ? state.report : null;
  return (
    <>
      <header className="page-head">
        <div className="container">
          <div className="eyebrow">ISO/IEC 27005</div>
          <h1>Gestão de risco cibernético</h1>
          <p className="lead">
            Identificação, análise, avaliação, tratamento e monitoramento de riscos no ciclo da ISO/IEC 27005, com base em
            evidências extraídas dos logs.
          </p>
        </div>
      </header>

      <section className="section-tight">
        <div className="container grid grid-2" style={{ gap: '2rem' }}>
          <Reveal>
            <div className="card" style={{ height: '100%' }}>
              <h3>Régua de risco</h3>
              <p className="small muted">Nível = Probabilidade × Impacto (1 a 5 cada). A mesma régua roda no backend.</p>
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Score</th>
                      <th>Nível</th>
                      <th>Prazo de tratamento</th>
                    </tr>
                  </thead>
                  <tbody>
                    {(
                      [
                        ['20–25', 'CRITICAL'],
                        ['12–19', 'HIGH'],
                        ['6–11', 'MEDIUM'],
                        ['1–5', 'LOW'],
                      ] as [string, RiskLevel][]
                    ).map(([range, level]) => (
                      <tr key={level}>
                        <td className="mono">{range}</td>
                        <td>
                          <LevelBadge level={level} />
                        </td>
                        <td>{LEVELS[level].sla}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <p className="small faint" style={{ marginTop: '1rem', marginBottom: 0 }}>
                Apetite de risco (ilustrativo): nenhum risco residual acima de Médio sem aceite formal do comitê.
              </p>
            </div>
          </Reveal>
          <Reveal delay={100}>
            <div className="card" style={{ height: '100%' }}>
              <h3>Achados do cenário na matriz</h3>
              {report ? <RiskMatrix findings={report.findings} /> : <div className="loader">Carregando…</div>}
            </div>
          </Reveal>
        </div>
      </section>

      <section className="section">
        <div className="container">
          <SectionHead eyebrow="Registro de riscos" title="Riscos inerentes e tratamento">
            Riscos de uma cooperativa financeira fictícia. Os de R-01 a R-09 têm detecção automatizada: quando o detector dispara, a
            probabilidade observada sobe.
          </SectionHead>
          <Reveal>
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>Risco</th>
                    <th className="num">P</th>
                    <th className="num">I</th>
                    <th>Inerente</th>
                    <th>Tratamento</th>
                    <th>KRI</th>
                  </tr>
                </thead>
                <tbody>
                  {RISK_REGISTER.map((r) => (
                    <tr key={r.id}>
                      <td className="mono">{r.id}</td>
                      <td style={{ minWidth: 220 }}>{r.risk}</td>
                      <td className="num">{r.likelihood}</td>
                      <td className="num">{r.impact}</td>
                      <td>
                        <LevelBadge level={levelFromScore(r.likelihood * r.impact)} score={r.likelihood * r.impact} />
                      </td>
                      <td className="small muted" style={{ minWidth: 220 }}>
                        {r.treatment}
                      </td>
                      <td className="mono small nowrap">{r.kri}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </Reveal>
        </div>
      </section>

      <section className="section" style={{ background: 'linear-gradient(180deg, transparent, var(--bg-2) 30%, transparent)' }}>
        <div className="container">
          <SectionHead eyebrow="Indicadores-chave de risco" title="10 KRIs calculados a cada auditoria">
            Cada indicador tem fórmula, fonte, limites âmbar e vermelho versionados no código e o controle ISO que monitora. A barra
            mostra as zonas e o marcador mostra o valor do cenário.
          </SectionHead>
          {report ? (
            <div className="grid grid-3">
              {report.kris.map((k, i) => (
                <Reveal key={k.id} delay={(i % 3) * 80}>
                  <KriCard kri={k} />
                </Reveal>
              ))}
            </div>
          ) : (
            <div className="loader">Carregando…</div>
          )}
        </div>
      </section>

      <section className="section">
        <div className="container grid grid-2" style={{ gap: '3rem' }}>
          <div>
            <SectionHead eyebrow="Normas e frameworks" title="Conformidade com evidência">
              O projeto não "cumpre" norma sozinho, mas gera automaticamente a evidência que auditoria interna e conformidade
              precisam.
            </SectionHead>
            <Reveal>
              <div className="grid" style={{ gap: '0.5rem' }}>
                {DOCS.map(([label, path]) => (
                  <a key={path} className="card card-hover" style={{ padding: '0.8rem 1.1rem', color: 'var(--text)' }} href={blob(path)} target="_blank" rel="noreferrer">
                    {label} <Icon name="arrow-up-right" className="faint" />
                  </a>
                ))}
              </div>
            </Reveal>
          </div>
          <div className="grid" style={{ gap: '0.75rem', alignContent: 'start' }}>
            {FRAMEWORKS.map((f, i) => (
              <Reveal key={f.name} delay={i * 60}>
                <div className="card" style={{ padding: '0.9rem 1.2rem' }}>
                  <strong>{f.name}</strong>
                  <div className="small muted">{f.detail}</div>
                </div>
              </Reveal>
            ))}
          </div>
        </div>
      </section>
    </>
  );
}
