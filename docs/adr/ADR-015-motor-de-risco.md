# ADR-015: Motor de Risco — Fatores Explícitos, Fórmula e Reincidência

- **Status:** Aceito
- **Data:** 2026-08-24

## Contexto

A Fase 7 implementa o módulo `risk`: consome `security.detection-alerts` (produzido por
`detection` na Fase 6, sem consumidor real até agora) e calcula, para cada correspondência
de regra, uma pontuação de risco final (0–100) determinística e explicável — RF-09,
RF-11 e o critério de conclusão da Fase 7 ("motor de risco determinístico, testado, com
fatores de risco explícitos na resposta da API").

`DetectionMatch` (Fase 6) já documentava a intenção de que o cálculo combinasse
"severidade, dispositivo, volume e reincidência". Ao detalhar essa fase, o fator
"dispositivo" foi revisado (ver seção "Alternativas Consideradas") porque o contrato
Kafka de `security.detection-alerts` (`DetectionMatchMessage`) não carrega o contexto de
dispositivo do evento original — apenas dados já resumidos da correspondência (regra,
ator, valores observados, MITRE, evidências). Buscar esse dado exigiria ou (a) alterar o
contrato Fase 6 já publicado e testado, ou (b) o módulo `risk` também consumir
`security.normalized-events` para reconstruir o contexto por `eventId`, introduzindo uma
condição de corrida entre dois tópicos independentes sem garantia de ordem relativa —
exatamente a classe de bug que a Fase 6 corrigiu para tópico único (chave de partição por
`correlationId`). Optou-se por um quarto fator autocontido (ver abaixo) que preserva a
mesma riqueza explicativa sem essas duas desvantagens.

## Decisão

### Quatro fatores, cada um deterministicamente calculável a partir de dados já em mãos

| Fator | Fonte | Contribuição |
|---|---|---|
| `SEVERITY` | `severity` da correspondência (definida na regra YAML) | LOW=10, MEDIUM=25, HIGH=45, CRITICAL=70 |
| `MITRE_TACTIC` | `mitreTactic` da correspondência | Exfiltration=15, Privilege Escalation=15, Credential Access=12, Persistence=10, Initial Access=8, Collection=8, Discovery=5, outro (futuro)=5 |
| `VOLUME_EXCEEDANCE` | `observedValue` vs. `threshold` da própria correspondência | `min(15, (observedValue - threshold) * 3)`, ou 0 quando `threshold <= 0` ou não há excedente |
| `ACTOR_RECURRENCE` | contagem de correspondências anteriores do mesmo `actorUserId`, de qualquer regra, na janela de 24h anterior a esta (mantida pelo próprio `risk`) | `min(15, contagemAnterior * 5)` |

`finalScore = clamp(0, 100, soma dos quatro fatores)`. Cada fator é devolvido
explicitamente na resposta da API (`RiskFactor{name, points, detail}`), nunca apenas o
número final — satisfazendo RF-09/RF-11 e RNF-03 (toda decisão de risco deve ser
auditável por um humano).

Os pesos acima são uma escolha de engenharia deliberada, documentada aqui (não
"mágica"): cobrem exatamente as 4 severidades e as 7 táticas MITRE presentes nas 15
regras da Fase 6 (Initial Access, Credential Access, Persistence, Collection,
Exfiltration, Privilege Escalation, Discovery — ver
`backend/detection/src/main/resources/detection-rules/**/*.yaml`), com margem para novas
táticas caírem no valor padrão sem exigir alteração de código.

### `ACTOR_RECURRENCE`: histórico próprio, em memória, de uma única instância

Mesma limitação conhecida e aceita da Fase 6 (`InMemoryEventHistory`): `ActorRiskHistory`
mantém uma janela deslizante de 24h por `actorUserId`, em memória, perdida a um reinício
do processo, sem escala horizontal. Aceitável para o MVP educacional de instância única
(ADR-001); um deploy distribuído exigiria armazenamento compartilhado (Redis, state
store) — registrado como roadmap futuro, não pendência desta fase. O motor consulta a
contagem **antes** de registrar a correspondência atual, para contar apenas o que já
tinha acontecido antes dela (mesmo padrão de "consulta antes de registrar" do
`DetectionEngine`).

### `risk` não sobrescreve `detection_matches`

`risk` não escreve na coleção `detection_matches` (nem a lê diretamente — receberia uma
violação do limite de domínio já documentado). Persiste sua própria avaliação em
`risk_assessments`, referenciando `matchId`/`correlationId`, e publica em um novo tópico,
`security.risk-scores` — o mesmo padrão da Fase 6 de criar o próximo tópico da cadeia
antes que seu consumidor real exista: o módulo `alert` (Fase 8) consumirá
`security.risk-scores` para criar o alerta persistente com a pontuação final já calculada.

### Chave de partição: `correlationId`, mantendo a lição da Fase 6

Tanto o listener de `security.detection-alerts` quanto o publisher de
`security.risk-scores` seguem particionamento por `correlationId` — o mesmo padrão
corrigido em ADR-014, agora aplicado desde o primeiro commit desta fase, sem precisar de
correção retroativa.

## Alternativas Consideradas

- **Fator "dispositivo" via reconsumo de `security.normalized-events`:** rejeitada por
  introduzir uma condição de corrida entre dois tópicos sem ordem relativa garantida
  entre si (ver Contexto). O ganho explicativo de um quarto fator autocontido
  (`ACTOR_RECURRENCE`) é equivalente sem esse risco.
- **Alterar `DetectionMatchMessage` (Fase 6) para incluir `deviceKnown`:** rejeitada;
  exigiria reabrir um contrato já publicado, testado e com CI verde, para um dado que o
  próprio `SameDeviceMultipleAccountsEvaluator` (RULE-015) já cobre como regra dedicada —
  o sinal "dispositivo suspeito" já existe no sistema, apenas expresso como regra
  acionada (e, portanto, já refletido em `SEVERITY`/`MITRE_TACTIC` quando essa regra
  dispara) em vez de fator aditivo separado.
- **`risk` reescrever `riskScore` em `detection_matches`:** rejeitada; violaria o limite
  de domínio "nenhum módulo acessa a coleção MongoDB de outro módulo diretamente" (ver
  `docs/architecture/overview.md`). `risk` mantém sua própria coleção.
- **Motor de risco estatístico/UEBA/ML:** fora de escopo do MVP (seção 22 da
  especificação original e `docs/architecture/technical-risks.md`); a arquitetura
  (fatores explícitos e independentes, porta `ActorRiskHistory` substituível) já permite
  uma futura implementação estatística sem alterar `alert`/`incident`.

## Consequências

- `risk` não depende de `detection` (nem de nenhum outro módulo de domínio) em tempo de
  compilação — o contrato é inteiramente via Kafka, reforçando o desacoplamento já
  estabelecido entre `detection` e `risk` em `docs/architecture/overview.md` ("`detection`
  decide *que* regra foi acionada, `risk` decide *quanto* de risco isso representa").
- `security.detection-alerts` passa a ter um consumidor real (Fase 7); `security.risk-scores`
  é criado nesta fase sem consumidor real até a Fase 8 — mesmo padrão já aceito para
  `security.detection-alerts` entre as Fases 6 e 7.
- Os pesos de `SEVERITY`/`MITRE_TACTIC`/`VOLUME_EXCEEDANCE`/`ACTOR_RECURRENCE` são
  constantes documentadas no código (`RiskScoreCalculator`) e nesta ADR — qualquer ajuste
  futuro de calibração deve atualizar ambos.

## Referências

- [ADR-012: MongoDB Real na Fase 3](ADR-012-mongodb-real-fase-3.md)
- [ADR-013: Pipeline de Ingestão e Normalização](ADR-013-pipeline-ingestao-normalizacao.md)
- [ADR-014: Motor de Detecção](ADR-014-motor-de-deteccao.md)
- [Catálogo de Regras de Detecção](../detection-rules/catalog.md)
- [Arquitetura](../architecture/overview.md)
