#!/usr/bin/env bash
#
# Pruebas de contrato (criterios de testing, eje B): Schemathesis genera pedidos a partir de
# docs/openapi.yaml (ejemplos + fuzzing) y valida que cada respuesta respete el contrato publicado:
# código de estado documentado, Content-Type, esquema del cuerpo y nunca un 5xx.
set -euo pipefail
RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
A="${API:-http://localhost:8080/ecommerce/api/v1}"
ST="${SCHEMATHESIS:-schemathesis}"
mkdir -p "$RAIZ/reportes"
TOKEN=$(curl -s -X POST "$A/auth/login" -H 'Content-Type: application/json' -d '{"email":"cliente@gomarket.com.ar","clave":"cliente123"}' \
  | python3 -c 'import sys,json;print(json.load(sys.stdin)["token"])')
# /auth/login y /auth/registro quedan afuera del fuzzing: el bloqueo por fuerza bruta (429) y el
# hash lento son correctos pero ensucian la medición; esos endpoints los cubre Newman con éxito y error.
"$ST" run "$RAIZ/docs/openapi.yaml" --url "$A" \
  -H "Authorization: Bearer $TOKEN" \
  --checks not_a_server_error,status_code_conformance,content_type_conformance,response_schema_conformance \
  --exclude-path /auth/login --exclude-path /auth/registro \
  --max-examples 25 --seed 4122026 \
  --report junit --report-dir "$RAIZ/reportes"
