#!/usr/bin/env bash
# Lab AF - RF02/RNF01 (ADR-007). Pre-requisito: docker compose up -d --build
#
#  1. ML no ar        -> classificacao 201 com versao do modelo
#  2. ML lento (3 s)  -> Core corta no timeout (1,5 s) e responde < 2 s (degradado)
#  3. ML parado       -> 200 degradado (com historico) ou 503 (sem historico), sem esperar
#  4. ML religado     -> volta a classificar pelo ML, sem restart do Core
#  5. Carga           -> k6 com 300 usuarios simultaneos (threshold p95 < 2 s)
#  6. Prometheus      -> % de classificacoes em ate 2 s medida pelo proprio Core
set -euo pipefail
cd "$(dirname "$0")/../.."

CORE=${CORE:-http://localhost:8080}
ML=${ML:-http://localhost:8001}
PROM=${PROM:-http://localhost:9090}

titulo() { printf '\n=== %s ===\n' "$1"; }
classificar() {  # $1 = colaboradorId
  curl -s -o /tmp/af-rnf01.json -w "HTTP %{http_code} em %{time_total}s" \
    -H 'Content-Type: application/json' -X POST "$CORE/api/competencias/classificacoes" \
    -d "{\"colaboradorId\":$1,\"avaliacoes\":[{\"competencia\":\"java\",\"acertos\":8,\"total\":10},{\"competencia\":\"sql\",\"acertos\":6,\"total\":10}]}"
  printf '  ->  %s\n' "$(cat /tmp/af-rnf01.json)"
}
novo_colaborador() {
  curl -s -H 'Content-Type: application/json' -X POST "$CORE/alunos" \
    -d "{\"email\":\"lab-rnf01-$1-$(date +%s%N)@teste.com\"}" | sed -E 's/.*"id":([0-9]+).*/\1/'
}

titulo "0. Estado inicial"
echo "ml-service: $(curl -s "$ML/health")"
echo "modelo:     $(curl -s "$ML/modelos/atual")"
COM_HIST=$(novo_colaborador hist)
SEM_HIST=$(novo_colaborador sem)
echo "colaboradores do lab: com historico=$COM_HIST, sem historico=$SEM_HIST"

titulo "1. ML no ar"
classificar "$COM_HIST"
# avaliacao diferente para nao cair no cache do Core nas etapas seguintes
corpo_unico() { echo "{\"colaboradorId\":$1,\"avaliacoes\":[{\"competencia\":\"lab$2\",\"acertos\":5,\"total\":10}]}"; }

titulo "2. ML lento (3 s por requisicao)"
curl -s -X PUT "$ML/lab/latencia?ms=3000" >/dev/null
curl -s -o /tmp/af-rnf01.json -w "HTTP %{http_code} em %{time_total}s" -H 'Content-Type: application/json' \
  -X POST "$CORE/api/competencias/classificacoes" -d "$(corpo_unico "$COM_HIST" lento)"
printf '  ->  %s\n' "$(cat /tmp/af-rnf01.json)"
curl -s -X PUT "$ML/lab/latencia?ms=0" >/dev/null

titulo "3. ML parado"
docker compose stop ml-service >/dev/null 2>&1
echo -n "com historico: "
curl -s -o /tmp/af-rnf01.json -w "HTTP %{http_code} em %{time_total}s" -H 'Content-Type: application/json' \
  -X POST "$CORE/api/competencias/classificacoes" -d "$(corpo_unico "$COM_HIST" parado)"
printf '  ->  %s\n' "$(cat /tmp/af-rnf01.json)"
echo -n "sem historico: "
curl -s -o /tmp/af-rnf01.json -w "HTTP %{http_code} em %{time_total}s" -H 'Content-Type: application/json' \
  -X POST "$CORE/api/competencias/classificacoes" -d "$(corpo_unico "$SEM_HIST" parado)"
printf '  ->  %s\n' "$(cat /tmp/af-rnf01.json)"

titulo "4. ML religado (Core nao reinicia)"
docker compose start ml-service >/dev/null 2>&1
for _ in $(seq 1 30); do curl -sf "$ML/health" >/dev/null && break; sleep 1; done
echo "ml-service: $(curl -s "$ML/health")"
curl -s -o /tmp/af-rnf01.json -w "HTTP %{http_code} em %{time_total}s" -H 'Content-Type: application/json' \
  -X POST "$CORE/api/competencias/classificacoes" -d "$(corpo_unico "$SEM_HIST" religado)"
printf '  ->  %s\n' "$(cat /tmp/af-rnf01.json)"

if [ "${PULAR_CARGA:-0}" != "1" ]; then
  titulo "5. Carga: 300 usuarios simultaneos (k6)"
  mkdir -p testes-carga/resultados
  # so o resumo final do k6 (linhas indentadas), sem as linhas de progresso "running (...)"
  docker compose --profile carga run --rm k6 2>&1 | grep -E "^ +(✓|✗|checks|http_req_duration|http_req_failed|iterations|vus_max)" || true
  echo "resumo completo: testes-carga/resultados/resumo-rnf01.json"
fi

titulo "6. Medido pelo Core (Prometheus, ultimos 5 min)"
q() { curl -s --get "$PROM/api/v1/query" --data-urlencode "query=$1" | sed -E 's/.*"value":\[[^,]*,"([^"]*)".*/\1/'; }
URI='uri="/api/competencias/classificacoes"'
echo "classificacoes em ate 2 s: $(q "sum(increase(http_server_requests_seconds_bucket{$URI,le=\"2.0\"}[5m])) / sum(increase(http_server_requests_seconds_count{$URI}[5m]))")"
echo "p95 (s):                   $(q "histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket{$URI}[5m])))")"
echo "por origem:                $(curl -s "$CORE/actuator/prometheus" | grep '^competencia_classificacoes_total' | tr '\n' ' ')"
echo "cache:                     $(curl -s "$CORE/actuator/prometheus" | grep '^competencia_cache_total' | tr '\n' ' ')"
