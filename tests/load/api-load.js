// Teste de carga da API do CoopShield SOC (k6). Exercita login e as principais
// leituras autenticadas; os limites de latencia e de erro abaixo sao o criterio de
// aprovacao (o k6 sai com codigo diferente de zero se algum for violado).
// Como executar: ver tests/load/README.md. Somente dados sinteticos.
import http from 'k6/http';
import { check, fail, group, sleep } from 'k6';

const BASE_URL = (__ENV.BASE_URL || 'http://localhost:8080').replace(/\/$/, '');
// Usuario sintetico semeado na inicializacao (backend/README.md). O perfil SOC_MANAGER
// le risco e auditoria de logs.
const USERNAME = __ENV.LOAD_USERNAME || 'synthetic-soc-manager-01';
const PASSWORD = __ENV.LOAD_PASSWORD || 'Synthetic#Pass123';
const VUS = Number(__ENV.LOAD_VUS || 10);
const DURATION = __ENV.LOAD_DURATION || '1m';
const LOGIN_RATE = Number(__ENV.LOAD_LOGIN_RATE || 2);

const JSON_HEADERS = { 'Content-Type': 'application/json' };

export const options = {
  scenarios: {
    // Analistas navegando: leituras autenticadas com o token obtido no setup.
    leitura: {
      executor: 'ramping-vus',
      exec: 'leitura',
      startVUs: 0,
      stages: [
        { duration: '20s', target: VUS },
        { duration: DURATION, target: VUS },
        { duration: '10s', target: 0 },
      ],
      gracefulRampDown: '10s',
    },
    // Logins em taxa constante: o hash de senha (BCrypt) e a parte mais cara.
    login: {
      executor: 'constant-arrival-rate',
      exec: 'login',
      rate: LOGIN_RATE,
      timeUnit: '1s',
      duration: DURATION,
      startTime: '20s',
      preAllocatedVUs: Math.max(2, LOGIN_RATE * 2),
      maxVUs: Math.max(4, LOGIN_RATE * 4),
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    checks: ['rate>0.99'],
    'http_req_duration{endpoint:login}': ['p(95)<800'],
    'http_req_duration{endpoint:me}': ['p(95)<200'],
    'http_req_duration{endpoint:risk-assessments}': ['p(95)<300'],
    'http_req_duration{endpoint:log-audits}': ['p(95)<300'],
    'http_req_duration{endpoint:log-audit-report}': ['p(95)<500'],
    'http_req_duration{endpoint:detection-rules}': ['p(95)<300'],
  },
  summaryTrendStats: ['avg', 'min', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
};

function authenticate() {
  const res = http.post(`${BASE_URL}/api/v1/auth/login`, JSON.stringify({ username: USERNAME, password: PASSWORD }), {
    headers: JSON_HEADERS,
    tags: { endpoint: 'login' },
  });
  const ok = check(res, {
    'login 200': (r) => r.status === 200,
    'login devolve accessToken': (r) => Boolean(r.json('accessToken')),
  });
  return ok ? res.json('accessToken') : null;
}

const auth = (token) => ({ headers: { Authorization: `Bearer ${token}` } });

/** Garante um relatorio de auditoria para as leituras (auditoria sobre o conjunto sintetico). */
export function setup() {
  const health = http.get(`${BASE_URL}/actuator/health`);
  if (health.status !== 200) fail(`backend indisponivel em ${BASE_URL} (health ${health.status})`);
  const token = authenticate();
  if (!token) fail(`login de ${USERNAME} falhou: confira usuario/senha sinteticos`);
  const sample = http.post(`${BASE_URL}/api/v1/audit/log-audits/sample`, null, auth(token));
  if (sample.status !== 201) fail(`nao foi possivel gerar o relatorio de exemplo (status ${sample.status})`);
  return { token, reportId: sample.json('reportId') };
}

export function leitura(data) {
  const params = (endpoint) => ({ ...auth(data.token), tags: { endpoint } });
  group('leituras autenticadas', () => {
    const me = http.get(`${BASE_URL}/api/v1/me`, params('me'));
    check(me, { 'me 200': (r) => r.status === 200 });

    const risk = http.get(`${BASE_URL}/api/v1/risk/assessments`, params('risk-assessments'));
    check(risk, { 'risk 200 com lista': (r) => r.status === 200 && Array.isArray(r.json()) });

    const rules = http.get(`${BASE_URL}/api/v1/detection/rules`, params('detection-rules'));
    check(rules, { 'regras 200 com lista': (r) => r.status === 200 && Array.isArray(r.json()) });

    const audits = http.get(`${BASE_URL}/api/v1/audit/log-audits?limit=20`, params('log-audits'));
    check(audits, { 'auditorias 200 com lista': (r) => r.status === 200 && Array.isArray(r.json()) });

    const report = http.get(`${BASE_URL}/api/v1/audit/log-audits/${data.reportId}`, params('log-audit-report'));
    check(report, { 'relatorio 200': (r) => r.status === 200 && r.json('reportId') === data.reportId });
  });
  sleep(1);
}

export function login() {
  authenticate();
}
