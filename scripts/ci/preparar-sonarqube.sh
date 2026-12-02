#!/usr/bin/env bash
#
# Prepara el SonarQube efímero de la CI: espera que arranque, reemplaza la clave por defecto,
# genera un token y crea el Quality Gate con las condiciones de los criterios de testing (eje B):
#   0 bugs Blocker/Critical · 0 vulnerabilidades · duplicación ≤ 3 % · rating A en confiabilidad
#   y seguridad · 100 % de security hotspots revisados.
# "0 bugs Blocker/Critical" queda cubierto por el rating A de confiabilidad (A = 0 bugs de cualquier severidad).
# Se evalúa sobre TODO el código (overall), no sólo sobre el código nuevo.
set -euo pipefail
S="${SONAR_URL:-http://localhost:9000}"
for _ in $(seq 1 120); do
  [ "$(curl -s "$S/api/system/status" | python3 -c 'import sys,json;print(json.load(sys.stdin)["status"])' 2>/dev/null)" = "UP" ] && break
  sleep 3
done
CLAVE="$(head -c 24 /dev/urandom | base64 | tr -dc 'A-Za-z0-9')Aa1!"
echo "::add-mask::$CLAVE"
# La imagen oficial arranca con la cuenta de fábrica (documentada por SonarSource) y obliga a cambiarla
# antes de usar la API: se reemplaza por una clave aleatoria que sólo vive en este job.
DE_FABRICA="admin"
curl -sf -H "Authorization: Basic $(printf '%s' "$DE_FABRICA:$DE_FABRICA" | base64)" -X POST "$S/api/users/change_password" \
  --data-urlencode "login=$DE_FABRICA" --data-urlencode "previousPassword=$DE_FABRICA" --data-urlencode "password=$CLAVE"
U="admin:$CLAVE"
TOKEN=$(curl -sf -u "$U" -X POST "$S/api/user_tokens/generate" -d "name=ci" | python3 -c 'import sys,json;print(json.load(sys.stdin)["token"])')
echo "::add-mask::$TOKEN"
# Métricas clásicas (Standard Experience) para que las condiciones coincidan con las de la cátedra.
curl -sf -u "$U" -X POST "$S/api/settings/set" -d "key=sonar.multi-quality-mode.enabled&value=false" || true
GATE="Catedra DAPII"
curl -sf -u "$U" -X POST "$S/api/qualitygates/create" --data-urlencode "name=$GATE" >/dev/null
while read -r METRICA OP ERROR; do
  curl -sf -u "$U" -X POST "$S/api/qualitygates/create_condition" --data-urlencode "gateName=$GATE" \
    -d "metric=$METRICA&op=$OP&error=$ERROR" >/dev/null
done <<'CONDICIONES'
vulnerabilities GT 0
reliability_rating GT 1
security_rating GT 1
duplicated_lines_density GT 3
security_hotspots_reviewed LT 100
CONDICIONES
curl -sf -u "$U" -X POST "$S/api/projects/create" -d "project=gomarket&name=GOMARKET" >/dev/null
curl -sf -u "$U" -X POST "$S/api/qualitygates/select" --data-urlencode "gateName=$GATE" -d "projectKey=gomarket"
echo "token=$TOKEN" >> "${GITHUB_OUTPUT:-/dev/stdout}"
echo "SonarQube listo con el Quality Gate '$GATE'"
