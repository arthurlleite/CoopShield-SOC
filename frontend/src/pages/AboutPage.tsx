import { Reveal, SectionHead } from '../components/ui';
import { PAINS, PHASES, REPO_URL, blob } from '../data/site';
import { Icon } from '../components/Icon';

export function AboutPage() {
  const done = PHASES.filter((p) => p.status === 'done').length;
  const LABEL = { done: 'concluída', partial: 'em andamento', planned: 'planejada' } as const;
  return (
    <>
      <header className="page-head">
        <div className="container">
          <div className="eyebrow">Sobre</div>
          <h1>Sobre o projeto</h1>
          <p className="lead">
            O CoopShield SOC foi planejado a partir de problemas observados em trabalhos, projetos e estágios: sistemas com falhas
            de segurança, processos sem automação e riscos sem medição confiável. O objetivo é tratá-los de ponta a ponta, da
            coleta de eventos ao relatório para a gestão.
          </p>
        </div>
      </header>

      <section className="section-tight">
        <div className="container grid grid-3">
          {PAINS.map((pain, i) => (
            <Reveal key={pain.title} delay={i * 100}>
              <div className="card" style={{ height: '100%' }}>
                <h3>{pain.title}</h3>
                <p className="muted small">{pain.text}</p>
                <p className="pain-answer small" style={{ margin: 0 }}>
                  {pain.answer}
                </p>
              </div>
            </Reveal>
          ))}
        </div>
      </section>

      <section className="section">
        <div className="container grid grid-2" style={{ gap: '3rem' }}>
          <div>
            <SectionHead eyebrow="Princípios" title="Princípios de construção" />
            <Reveal>
              <ul className="muted" style={{ paddingLeft: '1.2rem', display: 'grid', gap: '0.6rem' }}>
                <li>
                  <strong style={{ color: 'var(--text)' }}>Segurança desde o projeto:</strong> modelo de ameaças STRIDE antes do
                  código, RBAC, tokenização, CSP e trilha de auditoria imutável.
                </li>
                <li>
                  <strong style={{ color: 'var(--text)' }}>Automação no lugar de planilha:</strong> auditoria agendada, por API ou
                  CLI, com relatório pronto.
                </li>
                <li>
                  <strong style={{ color: 'var(--text)' }}>Medição explicável:</strong> todo score mostra seus fatores; todo achado
                  aponta a linha de log que o prova.
                </li>
                <li>
                  <strong style={{ color: 'var(--text)' }}>Decisões documentadas:</strong> 16 ADRs, documentação de GRC e roadmap
                  por fases.
                </li>
                <li>
                  <strong style={{ color: 'var(--text)' }}>Dados 100% sintéticos:</strong> nenhuma pessoa, empresa ou dado real.
                </li>
              </ul>
            </Reveal>
          </div>
          <div>
            <SectionHead eyebrow="Roadmap" title={`${done} de ${PHASES.length} fases concluídas.`} />
            <Reveal>
              <ol className="phase-list">
                {PHASES.map((p) => (
                  <li key={p.name}>
                    <span
                      className="phase-dot"
                      style={{
                        background: p.status === 'done' ? 'color-mix(in srgb, var(--status-good) 25%, transparent)' : 'var(--surface-3)',
                        color: p.status === 'done' ? 'var(--status-good)' : 'var(--text-3)',
                      }}
                      aria-hidden="true"
                    >
                      {p.status === 'done' ? <Icon name="check" /> : p.status === 'partial' ? <Icon name="circle-dashed" /> : '·'}
                    </span>
                    <span style={{ color: p.status === 'done' ? 'var(--text)' : 'var(--text-3)' }}>{p.name}</span>
                    <span className="small faint" style={{ marginLeft: 'auto' }}>
                      {LABEL[p.status]}
                    </span>
                  </li>
                ))}
              </ol>
            </Reveal>
          </div>
        </div>
      </section>

      <section className="section-tight" style={{ paddingBottom: '5rem' }}>
        <div className="container">
          <Reveal>
            <div className="callout">
              <h3>Independência e dados sintéticos</h3>
              <p className="muted">
                Projeto independente, educacional e de portfólio. Não possui vínculo com bancos, cooperativas, empresas de segurança
                ou instituições financeiras reais e não usa logotipos, identidade visual, nomes ou dados reais. IPs externos são de
                faixas reservadas para documentação (RFC 5737) e os MACs são localmente administrados.
              </p>
              <p className="small" style={{ margin: 0 }}>
                Desenvolvido por Arthur Carvalho Leite ·{' '}
                <a href={REPO_URL} target="_blank" rel="noreferrer">
                  código-fonte
                </a>{' '}
                ·{' '}
                <a href={blob('LICENSE')} target="_blank" rel="noreferrer">
                  licença MIT
                </a>
              </p>
            </div>
          </Reveal>
        </div>
      </section>
    </>
  );
}
