#!/usr/bin/env bash
# Lab AF - RF05/RNF02 (ADR-008). Pre-requisito: docker compose up -d --build
#
#  1. ml-service no ar    -> POST 202, treino conclui em poucos segundos
#  2. ml-service parado   -> POST ainda devolve 202 (RNF02): o pedido e aceito e a
#                             mensagem fica parada na fila ml.treinamento.solicitado
#  3. Painel do RabbitMQ  -> http://localhost:15672 (guest/guest); aqui, a contagem de
#                             mensagens pela API de management
#  4. ml-service religado -> o consumidor pega a mensagem parada e o status vira
#                             CONCLUIDO, sem reiniciar o Core
set -euo pipefail
cd "$(dirname "$0")/../.."

CORE=${CORE:-http://localhost:8080}
ML=${ML:-http://localhost:8001}
MQ=${MQ:-http://localhost:15672}
MQ_AUTH=${MQ_AUTH:-guest:guest}

titulo() { printf '\n=== %s ===\n' "$1"; }

solicitar_treino() {
  curl -s -o /tmp/af-rnf02.json -w "HTTP %{http_code} em %{time_total}s" \
    -H 'Content-Type: application/json' -X POST "$CORE/api/treinamentos" \
    -d '{"modelo":"classificador-competencia"}'
  printf '  ->  %s\n' "$(cat /tmp/af-rnf02.json)"
}

id_do_ultimo() {
  sed -E 's/.*"id":([0-9]+).*/\1/' /tmp/af-rnf02.json
}

consultar_treino() {  # $1 = id
  curl -s "$CORE/api/treinamentos/$1"
}

status_do_treino() {  # $1 = id
  consultar_treino "$1" | sed -E 's/.*"status":"([A-Z_]+)".*/\1/'
}

esperar_conclusao() {  # $1 = id, $2 = tentativas
  for _ in $(seq 1 "$2"); do
    [ "$(status_do_treino "$1")" = "CONCLUIDO" ] && return 0
    sleep 1
  done
  return 1
}

mensagens_na_fila() {  # $1 = nome da fila
  curl -s -u "$MQ_AUTH" "$MQ/api/queues/%2f/$1" | sed -E 's/.*"messages":([0-9]+).*/\1/'
}

titulo "0. Estado inicial"
echo "ml-service: $(curl -s "$ML/health")"

titulo "1. ml-service no ar: caminho feliz"
solicitar_treino
ID_FELIZ=$(id_do_ultimo)
esperar_conclusao "$ID_FELIZ" 20 || echo "(nao concluiu em 20s, verifique o ml-service)"
echo "treinamento $ID_FELIZ: $(consultar_treino "$ID_FELIZ")"

titulo "2. ml-service parado: o pedido e aceito do mesmo jeito (RNF02)"
docker compose stop ml-service >/dev/null 2>&1
solicitar_treino
ID=$(id_do_ultimo)
echo "treinamento $ID aceito (202) mesmo com o ml-service fora do ar"

titulo "3. Mensagem parada na fila (painel em $MQ, guest/guest)"
# o plugin de management do RabbitMQ so atualiza os contadores da fila a cada ~5s;
# sem esperar, a leitura fica com o valor antigo (parece 0 mesmo com mensagem parada).
sleep 6
echo "ml.treinamento.solicitado: $(mensagens_na_fila ml.treinamento.solicitado) mensagem(ns) parada(s)"
echo "status do treinamento enquanto o ML esta fora: $(consultar_treino "$ID")"

titulo "4. ml-service religado (Core nao reinicia)"
docker compose start ml-service >/dev/null 2>&1
for _ in $(seq 1 30); do curl -sf "$ML/health" >/dev/null 2>&1 && break; sleep 1; done
echo "ml-service: $(curl -s "$ML/health")"
esperar_conclusao "$ID" 20 || echo "(nao concluiu em 20s apos religar, verifique o consumidor)"
echo "treinamento $ID apos o ml-service voltar: $(consultar_treino "$ID")"
sleep 6  # mesma defasagem do passo 3: espera o management atualizar os contadores
echo "fila apos o consumo: $(mensagens_na_fila ml.treinamento.solicitado) mensagem(ns) parada(s)"
