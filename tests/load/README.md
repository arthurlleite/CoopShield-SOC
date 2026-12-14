# Teste de carga da API (k6)

> Projeto independente, educacional e de portfólio. Todos os dados são sintéticos.

[`api-load.js`](api-load.js) é um teste de carga em [k6](https://grafana.com/docs/k6/latest/)
para o backend. Ele roda dois cenários em paralelo:

| Cenário | O que faz | Carga padrão |
|---------|-----------|--------------|
| `leitura` | Analistas navegando com um token válido: `GET /api/v1/me`, `/api/v1/risk/assessments`, `/api/v1/detection/rules`, `/api/v1/audit/log-audits` e um relatório completo de auditoria | rampa até 10 usuários virtuais, 1 min sustentado |
| `login` | `POST /api/v1/auth/login` em taxa constante (o BCrypt é a operação mais cara da API) | 2 logins/s |

No `setup`, o script confere o `/actuator/health`, autentica o usuário sintético
`synthetic-soc-manager-01` (perfil que lê risco e auditoria de logs) e gera um relatório de
auditoria sobre o conjunto sintético (`POST /api/v1/audit/log-audits/sample`), usado nas
leituras.

## Critérios de aprovação

O k6 termina com código diferente de zero se qualquer limite for violado:

| Métrica | Limite |
|---------|--------|
| Taxa de erro HTTP (`http_req_failed`) | < 1 % |
| Checks que passaram | > 99 % |
| p95 do login | < 800 ms |
| p95 de `GET /api/v1/me` | < 200 ms |
| p95 das listagens (risco, regras, auditorias) | < 300 ms |
| p95 do relatório de auditoria completo | < 500 ms |

Os limites valem para a pilha local do Docker Compose numa máquina de desenvolvimento.
Não são SLA de produção: servem para pegar regressões grosseiras de desempenho.

## Como executar

1. Suba MongoDB, Kafka e o backend pelo Docker Compose e espere os health checks:

   ```bash
   cd infrastructure
   cp .env.example .env   # apenas na primeira vez
   docker compose up -d --build --wait mongodb kafka backend
   ```

2. Rode o k6 (instalado localmente ou pela imagem oficial):

   ```bash
   # k6 instalado (https://grafana.com/docs/k6/latest/set-up/install-k6/)
   k6 run tests/load/api-load.js

   # ou com Docker, sem instalar nada (Linux: troque host.docker.internal por localhost e use --network host)
   docker run --rm -i -e BASE_URL=http://host.docker.internal:8080 grafana/k6 run - < tests/load/api-load.js
   ```

3. Derrube a pilha: `docker compose down` (acrescente `-v` para apagar os volumes).

## Parâmetros (variáveis de ambiente)

| Variável | Padrão | Uso |
|----------|--------|-----|
| `BASE_URL` | `http://localhost:8080` | Endereço do backend |
| `LOAD_VUS` | `10` | Usuários virtuais do cenário `leitura` |
| `LOAD_DURATION` | `1m` | Duração do patamar de carga |
| `LOAD_LOGIN_RATE` | `2` | Logins por segundo do cenário `login` |
| `LOAD_USERNAME` / `LOAD_PASSWORD` | usuário e senha sintéticos semeados | Credenciais (somente sintéticas) |

Exemplo de rodada mais pesada: `k6 run -e LOAD_VUS=50 -e LOAD_DURATION=5m tests/load/api-load.js`.

## No GitHub Actions

O workflow [`load-test.yml`](../../.github/workflows/load-test.yml) roda o mesmo script sob
demanda (*Run workflow*, `workflow_dispatch`): sobe a pilha do Docker Compose no runner,
executa o k6 e publica o resumo como artefato. Ele não roda em push nem em pull request,
porque o resultado depende do hardware compartilhado do runner; o critério que bloqueia
merge continua sendo o pipeline de CI descrito em [docs/devsecops.md](../../docs/devsecops.md).
