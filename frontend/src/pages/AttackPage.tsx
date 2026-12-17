import { useState } from 'react';
import { TimelineChart } from '../components/charts';
import { LevelBadge, Reveal, SectionHead } from '../components/ui';
import { KILL_CHAIN, blob } from '../data/site';
import { useReport } from '../lib/report';
import { Icon } from '../components/Icon';

export function AttackPage() {
  const state = useReport();
  const report = state.status === 'ready' ? state.report : null;
  const [active, setActive] = useState(0);
  const phase = KILL_CHAIN[active];
  const findings = report?.findings.filter((f) => phase.findings.includes(f.id)) ?? [];

  return (
    <>
      <header className="page-head">
        <div className="container">
          <div className="eyebrow">Cenário de exemplo</div>
          <h1>Anatomia de uma intrusão</h1>
          <p className="lead">
            Madrugada de 10/12/2026 em uma cooperativa fictícia. Isoladamente, cada evento se confunde com ruído. Correlacionados
            por IP, usuário, MAC, VLAN, localização e horário, revelam seis fases da Cyber Kill Chain em menos de duas horas.
          </p>
        </div>
      </header>

      <section className="section-tight">
        <div className="container">
          <div className="chain" role="group" aria-label="Fases da Cyber Kill Chain">
            {KILL_CHAIN.map((p, i) => (
              <button key={p.key} aria-pressed={active === i} onClick={() => setActive(i)}>
                <strong style={{ display: 'block', color: 'inherit' }}>{p.name}</strong>
                <span className="small faint">{p.english}</span>
              </button>
            ))}
          </div>

          <div className="grid grid-2" style={{ marginTop: '1.5rem' }} key={phase.key}>
            <Reveal>
              <article className="card" style={{ height: '100%' }}>
                <div className="chips" style={{ marginBottom: '0.75rem' }}>
                  {phase.techniques.map((t) => (
                    <span key={t} className="chip">
                      {t}
                    </span>
                  ))}
                </div>
                <h2 style={{ fontSize: '1.6rem' }}>{phase.name}</h2>
                <p>{phase.what}</p>
                <h3 className="small faint" style={{ textTransform: 'uppercase', letterSpacing: '0.08em' }}>
                  O que os logs mostram
                </h3>
                <p className="mono small" style={{ background: 'var(--bg)', border: '1px solid var(--border)', borderRadius: 10, padding: '0.9rem' }}>
                  {phase.evidence}
                </p>
                <h3 className="small faint" style={{ textTransform: 'uppercase', letterSpacing: '0.08em' }}>
                  Controle que quebraria a cadeia
                </h3>
                <p style={{ marginBottom: 0 }}>{phase.control}</p>
              </article>
            </Reveal>
            <Reveal delay={100}>
              <div className="grid" style={{ gap: '0.75rem' }}>
                {findings.map((f) => (
                  <div key={f.id} className="card" style={{ padding: '1rem 1.2rem' }}>
                    <div style={{ display: 'flex', gap: '0.5rem', alignItems: 'center', flexWrap: 'wrap', marginBottom: '0.35rem' }}>
                      <span className="mono small faint">{f.id}</span>
                      <LevelBadge level={f.riskLevel} score={f.riskScore} />
                    </div>
                    <strong>{f.title}</strong>
                    <p className="small muted" style={{ margin: '0.4rem 0 0' }}>
                      {f.description}
                    </p>
                  </div>
                ))}
                {!report && <div className="loader">Carregando…</div>}
              </div>
            </Reveal>
          </div>
        </div>
      </section>

      <section className="section">
        <div className="container">
          <SectionHead eyebrow="Linha do tempo" title="Sequência completa em 24 horas">
            Cada marca é o início de um achado. Passe o mouse para ver o detalhe. Quase tudo acontece fora do expediente, o que já é,
            por si só, um sinal de risco.
          </SectionHead>
          <Reveal>
            <div className="card">{report ? <TimelineChart entries={report.timeline} /> : <div className="loader">Carregando…</div>}</div>
          </Reveal>
          <Reveal>
            <div className="callout" style={{ marginTop: '2rem' }}>
              <h3>Conclusão da auditoria</h3>
              <p className="muted">
                O <strong>mesmo IP externo</strong> varre, faz spraying e recebe a exfiltração. A <strong>conta comprometida</strong> é
                usada a partir do pool da VPN que inicia a movimentação lateral. Por isso o relatório recomenda tratar o conjunto como{' '}
                <strong>um único incidente</strong> e prioriza: bloqueio do IP, reset de credenciais e revogação de privilégio em 24 h;
                segmentação e MFA em até 7 dias.
              </p>
              <a href={blob('docs/grc/attack-anatomy.md')} target="_blank" rel="noreferrer">
                Ler a análise completa <Icon name="arrow-up-right" />
              </a>
            </div>
          </Reveal>
        </div>
      </section>
    </>
  );
}
