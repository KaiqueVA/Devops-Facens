#!/usr/bin/env bash
# Lab AF - RF04 + RNF03 (ADR-010). Pre-requisito: docker compose up -d --build
#
#  1. Acesso           -> sem token 401 pelo gateway; porta 8085 do agente nao e publicada
#  2. Ferramentas      -> cada papel enxerga so a sua lista
#  3. Consultas        -> rodam direto, com o JWT do usuario (ranking chega mascarado pelo gateway)
#  4. Autorizacao      -> "conclui o curso" vira proposta; nada muda no Core ate aprovar
#  5. Recusa           -> recusada nao executa; segunda decisao da 409
#  6. Papel            -> colaborador nao consegue pedir treino; gestor propoe e, aprovado, o RF05 recebe
#  7. Dono             -> ninguem decide proposta de outro (404)
#  8. Auditoria        -> toda chamada de ferramenta registrada; log sem token
#
# GATEWAY (padrao http://localhost:9000).
set -euo pipefail
cd "$(dirname "$0")/../.."

GATEWAY=${GATEWAY:-http://localhost:9000}
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

titulo() { printf '\n=== %s ===\n' "$1"; }
login() {
  curl -s -H 'Content-Type: application/json' -X POST "$GATEWAY/api/auth/login" \
    -d "{\"usuario\":\"$1\",\"senha\":\"$2\"}" | sed -E 's/.*"token":"([^"]+)".*/\1/'
}
# $1 rotulo, $2 metodo, $3 caminho, $4 token (opcional), $5 corpo (opcional), $6 limite de caracteres
chamar() {
  local args=(-s -o "$TMP/corpo" -w '%{http_code}' -X "$2" "$GATEWAY$3")
  [ -n "${4:-}" ] && args+=(-H "Authorization: Bearer $4")
  [ -n "${5:-}" ] && args+=(-H 'Content-Type: application/json' -d "$5")
  STATUS=$(curl "${args[@]}")
  printf '%-52s HTTP %s  %s\n' "$1" "$STATUS" "$(head -c "${6:-220}" "$TMP/corpo")"
}
perguntar() {  # $1 rotulo, $2 token, $3 mensagem
  chamar "$1" POST /api/agentes/conversas "$2" "{\"mensagem\":\"$3\"}" 600
}
proposta_id() { sed -nE 's/.*"propostas":\[\{"id":([0-9]+).*/\1/p' "$TMP/corpo"; }
cursos_concluidos() {
  curl -s -H "Authorization: Bearer $1" "$GATEWAY/alunos/1" | sed -nE 's/.*"cursosConcluidos":([0-9]+).*/\1/p'
}

COLAB=$(login colaborador colaborador123)
GESTOR=$(login gestor gestor123)

titulo "0. Agente no ar"
echo "agente-service: $(docker inspect -f '{{.State.Health.Status}}' gamificacao-agente 2>/dev/null || echo '?')"
echo "porta 8085 no host: $(curl -s -o /dev/null -w '%{http_code}' --max-time 2 http://localhost:8085/actuator/health || true) (000 = nao publicada, so pelo gateway)"

titulo "1. Sem token (RNF03)"
chamar "POST /api/agentes/conversas sem token" POST /api/agentes/conversas "" '{"mensagem":"ranking"}'
chamar "POST /api/agentes/propostas/1/aprovar sem token" POST /api/agentes/propostas/1/aprovar ""

titulo "2. Ferramentas por papel (o LLM so enxerga estas)"
chamar "colaborador: GET /api/agentes/ferramentas" GET /api/agentes/ferramentas "$COLAB" "" 0
sed -E 's/.*"llm":"([^"]+)".*/   llm: \1/' "$TMP/corpo"; echo
grep -oE '"nome":"[^"]+"' "$TMP/corpo" | sed 's/"nome":/   - /' | tr -d '"'
chamar "gestor: GET /api/agentes/ferramentas" GET /api/agentes/ferramentas "$GESTOR" "" 0
grep -oE '"nome":"[^"]+"' "$TMP/corpo" | sed 's/"nome":/   - /' | tr -d '"'

titulo "3. Consultas rodam direto (JWT do usuario)"
perguntar "colaborador: qual meu nivel de competencia?" "$COLAB" "Qual meu nivel de competencia?"
perguntar "colaborador: mostre o ranking top 3" "$COLAB" "Mostre o ranking top 3"

titulo "4. Acao que altera dados vira proposta (RF04)"
ANTES=$(cursos_concluidos "$COLAB")
echo "cursosConcluidos do aluno 1 antes: $ANTES"
perguntar "colaborador: conclui o curso Java com media 9" "$COLAB" "Conclui o curso Java com media 9"
P1=$(proposta_id)
echo "cursosConcluidos depois da proposta (sem aprovar): $(cursos_concluidos "$COLAB")"
chamar "colaborador: aprova a proposta #$P1" POST "/api/agentes/propostas/$P1/aprovar" "$COLAB"
echo "cursosConcluidos depois de aprovar: $(cursos_concluidos "$COLAB")"
chamar "colaborador: aprova #$P1 de novo" POST "/api/agentes/propostas/$P1/aprovar" "$COLAB"

titulo "5. Recusa"
perguntar "colaborador: terminei o curso de SQL, nota 6" "$COLAB" "Terminei o curso de SQL, nota 6"
P2=$(proposta_id)
chamar "colaborador: recusa #$P2" POST "/api/agentes/propostas/$P2/recusar" "$COLAB"
chamar "colaborador: tenta aprovar #$P2 depois" POST "/api/agentes/propostas/$P2/aprovar" "$COLAB"
echo "cursosConcluidos (nao mudou com a recusa): $(cursos_concluidos "$COLAB")"

titulo "6. Ferramenta fora do papel"
perguntar "colaborador: quero treinar um novo modelo" "$COLAB" "Quero treinar um novo modelo"
perguntar "gestor: quero treinar um novo modelo" "$GESTOR" "Quero treinar um novo modelo"
P3=$(proposta_id)
TREINOS_ANTES=$(curl -s -H "Authorization: Bearer $GESTOR" "$GATEWAY/api/treinamentos" | { grep -o '"id"' || true; } | wc -l)

titulo "7. So o dono decide"
chamar "colaborador: tenta aprovar a #$P3 do gestor" POST "/api/agentes/propostas/$P3/aprovar" "$COLAB"
chamar "gestor: aprova a #$P3" POST "/api/agentes/propostas/$P3/aprovar" "$GESTOR"
TREINOS_DEPOIS=$(curl -s -H "Authorization: Bearer $GESTOR" "$GATEWAY/api/treinamentos" | { grep -o '"id"' || true; } | wc -l)
echo "treinamentos no RF05: antes=$TREINOS_ANTES depois=$TREINOS_DEPOIS"

titulo "8. Auditoria"
chamar "colaborador: GET /api/agentes/auditoria" GET /api/agentes/auditoria "$COLAB" "" 0
echo "   registros visiveis ao colaborador: $({ grep -o '"sequencia"' "$TMP/corpo" || true; } | wc -l) (de outros usuarios: $(grep -oE '"usuarioId":[0-9]+' "$TMP/corpo" | grep -vc '"usuarioId":1$' || true))"
chamar "gestor: GET /api/agentes/auditoria" GET /api/agentes/auditoria "$GESTOR" "" 0
echo "   registros visiveis ao gestor: $({ grep -o '"sequencia"' "$TMP/corpo" || true; } | wc -l)"
logs=$(docker compose logs --no-color agente-service)
echo
echo "$logs" | grep 'auditoria.agente' | sed -E 's/^.*auditoria\.agente +: //' | tail -14
echo
printf 'tokens no log do agente: %s\n' "$(echo "$logs" | grep -cF "${COLAB:0:40}" || true)"
