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
token() { curl -s -X POST "$A/auth/login" -H 'Content-Type: application/json' -d "{\"email\":\"$1\",\"clave\":\"$2\"}" \
  | python3 -c 'import sys,json;print(json.load(sys.stdin)["token"])'; }
CHEQUEOS=not_a_server_error,status_code_conformance,content_type_conformance,response_schema_conformance
# Pasada 1 · CLIENTE: catálogo, pedidos e IA. /auth/login y /auth/registro quedan afuera del fuzzing
# (el bloqueo por fuerza bruta y el hash lento ensucian la medición); los cubre Newman con éxito y error.
"$ST" run "$RAIZ/docs/openapi.yaml" --url "$A" -H "Authorization: Bearer $(token cliente@gomarket.com.ar cliente123)" \
  --checks "$CHEQUEOS" --exclude-path /auth/login --exclude-path /auth/registro \
  --exclude-path-regex '^/admin/' --exclude-path /auth/usuarios --exclude-path '/pedidos/{id}/confirmar' \
  --max-examples 25 --seed 4122026 --report junit --report-dir "$RAIZ/reportes/contrato-cliente"
# Pasada 2 · ADMIN: endpoints de administración (con el rol que corresponde, para no medir sólo 403).
"$ST" run "$RAIZ/docs/openapi.yaml" --url "$A" -H "Authorization: Bearer $(token admin@gomarket.com.ar admin123)" \
  --checks "$CHEQUEOS" --include-path-regex '^/admin/|^/auth/usuarios$|/confirmar$' \
  --max-examples 25 --seed 4122026 --report junit --report-dir "$RAIZ/reportes/contrato-admin"
# El fuzzing pudo apagar la IA (PUT /admin/ia/habilitada con false): se deja como estaba.
curl -s -o /dev/null -X PUT "$A/admin/ia/habilitada" -H "Authorization: Bearer $(token admin@gomarket.com.ar admin123)" \
  -H 'Content-Type: application/json' -d '{"habilitada":true}'
