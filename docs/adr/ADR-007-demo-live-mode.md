# ADR-007: Separação entre Demo Mode e Live Mode

- **Status:** Aceito
- **Data:** 2026-08-05

## Contexto

O front-end precisa funcionar em dois contextos muito diferentes: publicado
estaticamente no GitHub Pages (sem backend disponível) e executado localmente contra o
backend real via Docker Compose. Ambos os contextos devem compartilhar a mesma base de
código de UI, para evitar duplicidade e divergência visual/funcional.

## Decisão

Implementar uma camada de acesso a dados no front-end com duas implementações da mesma
interface:

- **DEMO_MODE:** lê arquivos JSON sintéticos estáticos (cenários, eventos, alertas,
  incidentes pré-computados), executa a lógica de simulação inteiramente no navegador,
  não exige autenticação real e deixa explícito na interface que se trata de uma
  demonstração.
- **LIVE_MODE:** consome a API REST do backend Spring Boot, com autenticação JWT real,
  eventos publicados/consumidos via Kafka e persistidos em MongoDB.

O modo é selecionado por variável de ambiente de build do front-end, nunca por dado
sensível ou segredo.

## Alternativas Consideradas

- **Duas bases de código de front-end separadas (uma para demo, outra para live):**
  rejeitada por gerar duplicação de UI e risco de divergência entre o que é
  demonstrado publicamente e o que de fato existe no sistema completo.
- **Backend real hospedado publicamente para a demonstração:** rejeitado no MVP por
  custo e superfície de exposição desnecessária para um projeto de portfólio (ver
  [ADR-005](ADR-005-github-pages-demo.md)).

## Consequências

- É necessário definir uma interface comum de acesso a dados (ex.: `DataGateway`) com
  duas implementações, mantendo os componentes de UI agnósticos ao modo.
- É necessário garantir que nenhuma implementação de `DEMO_MODE` dependa de rede ou
  segredo.
- Testes de front-end devem cobrir ambos os modos onde aplicável.

## Implementação (Fases 10 e 13)

- A interface comum é `DataGateway` (`frontend/src/lib/gateway.ts`), com `liveGateway`
  (cliente HTTP da API) e `demoGateway` (motor local em `frontend/src/lib/demo`). As páginas
  só conhecem a interface.
- **Ajuste em relação à decisão original:** o modo não é fixado no build. Um único build
  (o do GitHub Pages e o da imagem Docker) começa em `DEMO_MODE` e passa a `LIVE_MODE`
  quando o usuário entra numa API em `#/entrar`; sair volta à demonstração. Assim o site
  público também pode ser apontado para um backend local, e não há dois artefatos para
  manter. `VITE_API_URL` define apenas a URL sugerida da API (e entra no `connect-src` da
  CSP); nenhum segredo é embarcado.
- A demonstração usa catálogos estáticos no formato exato dos DTOs (cenários, personagens,
  regras e playbooks convertidos dos YAML do backend) e um motor puro que espelha detecção,
  risco, máquinas de estado de alerta e incidente, playbooks simulados, métricas do SOC e
  destokenização. O histórico inicial é gerado por esse motor na carga, então é sempre
  recente e coerente. O perfil simulado é escolhido na tela de entrada e respeita a mesma
  matriz de permissões do `SecurityConfig`.
- A interface deixa o modo explícito: indicador "Demo · perfil" ou "Ao vivo · perfil" na
  navegação e uma nota de origem dos dados em cada página do SOC.
- Testes: Vitest cobre o motor, o gateway, a sessão e o cliente HTTP; o smoke E2E percorre o
  fluxo de demonstração. O Live Mode é verificado pelo espelhamento dos DTOs e pelo
  mapeamento de endpoints testado no gateway.

## Referências

- [ADR-005: GitHub Pages em Modo Demonstrativo](ADR-005-github-pages-demo.md)
- [Arquitetura](../architecture/overview.md)
