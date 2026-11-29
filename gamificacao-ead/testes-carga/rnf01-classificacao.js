// RNF01 - "Responder a 95% das consultas de classificacao em ate 2 segundos,
//          sob carga de 300 usuarios simultaneos." (ADR-007)
//
// Rodar (com a stack no ar):  docker compose --profile carga run --rm k6
// Resumo gravado em:          testes-carga/resultados/resumo-rnf01.json
import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const COLABORADORES = 60;
const COMPETENCIAS = ['java', 'sql', 'docker', 'python', 'git', 'testes'];
const JSON_HEADERS = { headers: { 'Content-Type': 'application/json' } };

export const options = {
  scenarios: {
    rnf01: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: [
        { duration: '30s', target: 300 }, // sobe ate 300 usuarios simultaneos
        { duration: '90s', target: 300 }, // sustenta 300
        { duration: '10s', target: 0 },
      ],
      gracefulRampDown: '5s',
    },
  },
  thresholds: {
    // o proprio requisito: p95 da classificacao abaixo de 2 s; o teste FALHA se nao atender
    'http_req_duration{endpoint:classificar}': ['p(95)<2000'],
    'checks{endpoint:classificar}': ['rate>0.99'],
    'http_req_failed{endpoint:classificar}': ['rate<0.01'],
  },
  summaryTrendStats: ['avg', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
};

export function setup() {
  const ids = [];
  const sufixo = Date.now();
  for (let i = 0; i < COLABORADORES; i++) {
    const r = http.post(`${BASE}/alunos`, JSON.stringify({ email: `carga-${sufixo}-${i}@teste.com` }), JSON_HEADERS);
    if (r.status !== 201) {
      throw new Error(`nao consegui criar colaborador: HTTP ${r.status} ${r.body}`);
    }
    ids.push(r.json('id'));
  }
  return { ids };
}

function inteiro(max) {
  return Math.floor(Math.random() * (max + 1));
}

function avaliacoesAleatorias() {
  // 1 a 3 competencias com 10 questoes: ~1.300 combinacoes, entao o cache ajuda mas nao responde tudo
  const n = 1 + inteiro(2);
  const escolhidas = [...COMPETENCIAS].sort(() => Math.random() - 0.5).slice(0, n);
  return escolhidas.map((c) => ({ competencia: c, acertos: inteiro(10), total: 10 }));
}

export default function (dados) {
  const id = dados.ids[inteiro(dados.ids.length - 1)];
  const corpo = JSON.stringify({ colaboradorId: id, avaliacoes: avaliacoesAleatorias() });

  const r = http.post(`${BASE}/api/competencias/classificacoes`, corpo,
    Object.assign({ tags: { endpoint: 'classificar' } }, JSON_HEADERS));
  check(r, {
    'classificou (201)': (res) => res.status === 201,
    'nivel valido': (res) => ['INICIANTE', 'INTERMEDIARIO', 'AVANCADO'].includes(res.json('nivel')),
  }, { endpoint: 'classificar' });

  if (Math.random() < 0.3) {
    const c = http.get(`${BASE}/api/colaboradores/${id}/competencia`, { tags: { endpoint: 'consultar' } });
    check(c, { 'consulta ok': (res) => res.status === 200 }, { endpoint: 'consultar' });
  }
  sleep(1); // tempo de "pensar" de um usuario real entre uma acao e outra
}
