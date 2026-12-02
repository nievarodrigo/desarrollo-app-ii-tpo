#!/usr/bin/env bash
#
# OWASP ZAP (criterios de testing, eje D): baseline sobre la tienda + escaneo ACTIVO autenticado
# sobre la API (a partir del OpenAPI, con un JWT de ADMIN para llegar a todos los endpoints).
# Falla si hay alguna alerta High. Las Medium se listan para justificarlas una por una en el informe.
# Necesita Docker y el sistema levantado en localhost:8080.
set -uo pipefail
RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
A="${API:-http://localhost:8080/ecommerce/api/v1}"
IMAGEN="ghcr.io/zaproxy/zaproxy:2.16.1"
SALIDA="$RAIZ/reportes/zap"; mkdir -p "$SALIDA"; chmod 777 "$SALIDA"
cp "$RAIZ/docs/openapi.yaml" "$SALIDA/openapi.yaml"
TOKEN=$(curl -s -X POST "$A/auth/login" -H 'Content-Type: application/json' -d '{"email":"admin@gomarket.com.ar","clave":"admin123"}' \
  | python3 -c 'import sys,json;print(json.load(sys.stdin)["token"])')

for intento in 1 2 3 4; do docker pull -q "$IMAGEN" && break; echo "reintento de descarga $intento"; sleep 10; done

echo "== Baseline (pasivo) sobre la tienda"
docker run --rm --network host -v "$SALIDA:/zap/wrk:rw" "$IMAGEN" \
  zap-baseline.py -t http://localhost:8080/ecommerce/ -J baseline.json -r baseline.html -I -m 2

echo "== Activo autenticado sobre la API (OpenAPI)"
docker run --rm --network host -v "$SALIDA:/zap/wrk:rw" \
  -e ZAP_AUTH_HEADER=Authorization -e ZAP_AUTH_HEADER_VALUE="Bearer $TOKEN" "$IMAGEN" \
  zap-api-scan.py -t openapi.yaml -f openapi -O "$A" -J api.json -r api.html -I \
  -z "-config scanner.maxScanDurationInMins=8 -config scanner.threadPerHost=4"

python3 - "$SALIDA" <<'PY'
import json, sys, pathlib
salida = pathlib.Path(sys.argv[1]); altas = 0; lineas = ["## OWASP ZAP", "", "| Escaneo | Riesgo | Alerta | Instancias |", "|---|---|---|---|"]
for nombre in ("baseline", "api"):
    f = salida / f"{nombre}.json"
    if not f.exists():
        print(f"falta {f}"); sys.exit(2)
    for sitio in json.loads(f.read_text()).get("site", []):
        for a in sitio.get("alerts", []):
            riesgo = int(a["riskcode"])
            altas += riesgo == 3
            if riesgo >= 1:
                lineas.append(f"| {nombre} | {['Info','Low','Medium','High'][riesgo]} | {a['name']} | {len(a.get('instances', []))} |")
lineas.append(""); lineas.append(f"**Alertas High: {altas}**")
texto = "\n".join(lineas); print(texto)
(salida / "resumen.md").write_text(texto + "\n")
import os
if os.environ.get("GITHUB_STEP_SUMMARY"):
    open(os.environ["GITHUB_STEP_SUMMARY"], "a").write(texto + "\n")
sys.exit(1 if altas else 0)
PY
