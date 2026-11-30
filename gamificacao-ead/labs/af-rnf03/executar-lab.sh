#!/usr/bin/env bash
# Lab AF - RNF03 (ADR-009). Pre-requisito: docker compose up -d --build
#
#  1. Sem token / token invalido   -> 401 e a requisicao nao chega ao Core
#  2. Login                        -> senha errada 401; colaborador e gestor recebem JWT
#  3. Colaborador fora do escopo   -> 403 nos dados de outro colaborador
#  4. Regras por papel             -> so GESTOR matricula, classifica e pede treinamento
#  5. Dados pessoais               -> colaborador ve e-mail dos outros mascarado; gestor ve completo
#  6. Logs                         -> log de acesso com usuario e papel, sem e-mail, senha nem token
#
# Variaveis: GATEWAY (padrao http://localhost:9000) e LOG_GATEWAY (arquivo de log quando o gateway
# roda fora do Docker; no Docker o lab le "docker compose logs gateway").
set -euo pipefail
cd "$(dirname "$0")/../.."

GATEWAY=${GATEWAY:-http://localhost:9000}
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

titulo() { printf '\n=== %s ===\n' "$1"; }
# $1 = rotulo, $2 = metodo, $3 = caminho, $4 = token (opcional), $5 = corpo (opcional)
chamar() {
  local args=(-s -o "$TMP/corpo" -w '%{http_code}' -X "$2" "$GATEWAY$3")
  [ -n "${4:-}" ] && args+=(-H "Authorization: Bearer $4")
  [ -n "${5:-}" ] && args+=(-H 'Content-Type: application/json' -d "$5")
  STATUS=$(curl "${args[@]}")
  printf '%-58s HTTP %s  %s\n' "$1" "$STATUS" "$(head -c 160 "$TMP/corpo")"
}
login() {  # $1 usuario, $2 senha -> imprime o token
  curl -s -H 'Content-Type: application/json' -X POST "$GATEWAY/api/auth/login" \
    -d "{\"usuario\":\"$1\",\"senha\":\"$2\"}" | sed -E 's/.*"token":"([^"]+)".*/\1/'
}
id_de() { sed -E 's/.*"id":([0-9]+).*/\1/' "$TMP/corpo"; }

titulo "0. Gateway no ar"
echo "health: $(curl -s "$GATEWAY/actuator/health")"

titulo "1. Sem token e com token invalido (RNF03: 401)"
chamar "GET /ranking sem token" GET /ranking
chamar "GET /api/colaboradores/1/competencia sem token" GET /api/colaboradores/1/competencia
chamar "POST /api/agentes/conversas sem token" POST /api/agentes/conversas "" '{"mensagem":"oi"}'
TOKEN_COLAB=$(login colaborador colaborador123)
ADULTERADO="${TOKEN_COLAB%?????}AAAAA"
chamar "GET /ranking com assinatura adulterada" GET /ranking "$ADULTERADO"
chamar "GET /ranking com token que nao e JWT" GET /ranking "abc.def.ghi"

titulo "2. Login (POST /api/auth/login)"
chamar "senha errada" POST /api/auth/login "" '{"usuario":"gestor","senha":"errada"}'
chamar "usuario inexistente (e-mail)" POST /api/auth/login "" '{"usuario":"maria.silva@empresa.com","senha":"x"}'
curl -s -H 'Content-Type: application/json' -X POST "$GATEWAY/api/auth/login" \
  -d '{"usuario":"colaborador","senha":"colaborador123"}' | sed -E 's/"token":"[^"]{12}[^"]*"/"token":"<JWT omitido>"/' \
  | xargs -0 printf 'colaborador -> %s\n'
TOKEN_GESTOR=$(login gestor gestor123)
echo "gestor      -> token emitido (${#TOKEN_GESTOR} caracteres)"

titulo "3. Colaborador (usuarioId=1) so acessa os proprios dados"
chamar "gestor: GET /alunos/1" GET /alunos/1 "$TOKEN_GESTOR"
if [ "$STATUS" != "200" ]; then  # banco novo: o primeiro aluno matriculado vira o id 1 do colaborador
  chamar "gestor: POST /alunos (cria o aluno 1 do colaborador)" POST /alunos "$TOKEN_GESTOR" \
    "{\"email\":\"colaborador.lab@teste.com\"}"
fi
chamar "gestor: POST /alunos (outro colaborador)" POST /alunos "$TOKEN_GESTOR" \
  "{\"email\":\"outro.colaborador.$(date +%s)@teste.com\"}"
OUTRO=$(id_de)
chamar "gestor: POST /alunos/$OUTRO/conclusoes (entra no ranking)" POST "/alunos/$OUTRO/conclusoes" "$TOKEN_GESTOR" \
  '{"curso":"Java","media":9}'
chamar "colaborador: GET /alunos/1 (proprio)" GET /alunos/1 "$TOKEN_COLAB"
chamar "colaborador: GET /alunos/$OUTRO (de outro)" GET "/alunos/$OUTRO" "$TOKEN_COLAB"
chamar "colaborador: GET /api/colaboradores/$OUTRO/competencia" GET "/api/colaboradores/$OUTRO/competencia" "$TOKEN_COLAB"
chamar "colaborador: POST /alunos/$OUTRO/conclusoes" POST "/alunos/$OUTRO/conclusoes" "$TOKEN_COLAB" \
  '{"curso":"Java","media":9}'
chamar "gestor: GET /api/colaboradores/$OUTRO/competencia" GET "/api/colaboradores/$OUTRO/competencia" "$TOKEN_GESTOR"

titulo "4. Regras por papel"
TREINO='{"modelo":"classificador-competencia"}'
CLASSIF="{\"colaboradorId\":1,\"avaliacoes\":[{\"competencia\":\"java\",\"acertos\":8,\"total\":10}]}"
chamar "colaborador: POST /api/treinamentos" POST /api/treinamentos "$TOKEN_COLAB" "$TREINO"
chamar "colaborador: POST /api/competencias/classificacoes" POST /api/competencias/classificacoes "$TOKEN_COLAB" "$CLASSIF"
chamar "colaborador: POST /alunos" POST /alunos "$TOKEN_COLAB" '{"email":"x@teste.com"}'
chamar "colaborador: GET /eventos/outbox" GET /eventos/outbox "$TOKEN_COLAB"
chamar "gestor: POST /api/treinamentos (passa; Core decide)" POST /api/treinamentos "$TOKEN_GESTOR" "$TREINO"
chamar "gestor: POST /api/competencias/classificacoes" POST /api/competencias/classificacoes "$TOKEN_GESTOR" "$CLASSIF"

titulo "5. Dados pessoais no ranking"
chamar "colaborador: GET /ranking?tamanho=3" GET "/ranking?tamanho=3" "$TOKEN_COLAB"
chamar "gestor:      GET /ranking?tamanho=3" GET "/ranking?tamanho=3" "$TOKEN_GESTOR"

titulo "6. Logs do gateway (acesso + auditoria)"
if [ -n "${LOG_GATEWAY:-}" ]; then logs=$(cat "$LOG_GATEWAY"); else logs=$(docker compose logs --no-color gateway); fi
echo "$logs" | grep -E ' acesso | auditoria\.acesso |LoginController' | sed -E 's/^.*(INFO|WARN) [0-9]+ --- \[[^]]*\] \[[^]]*\] //' | tail -25
echo
printf 'e-mails completos no log: %s\n' "$(echo "$logs" | grep -oE '[[:alnum:]._-]{2,}@[[:alnum:].-]+' | grep -vc '\*\*\*' || true)"
printf 'senhas no log:            %s\n' "$(echo "$logs" | grep -cE 'colaborador123|gestor123' || true)"
printf 'tokens no log:            %s\n' "$(echo "$logs" | grep -cF "${TOKEN_COLAB:0:40}" || true)"
