#!/usr/bin/env bash
#
# Después del análisis: espera que SonarQube termine de procesarlo, aplica la revisión versionada de
# security hotspots (sonar/hotspots-revisados.json) y verifica el Quality Gate de la cátedra.
# Imprime el resumen en el log y en el resumen del job. Sale ≠ 0 si el gate no pasa.
set -uo pipefail
RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
S="${SONAR_URL:-http://localhost:9000}"; T="$1"
TAREA=$(sed -n 's/^ceTaskId=//p' "$RAIZ/target/sonar/report-task.txt")
for _ in $(seq 1 120); do
  E=$(curl -s -u "$T:" "$S/api/ce/task?id=$TAREA" | python3 -c 'import sys,json;print(json.load(sys.stdin)["task"]["status"])')
  [ "$E" = SUCCESS ] && break; [ "$E" = FAILED ] && { echo "El análisis falló en SonarQube"; exit 1; }; sleep 3
done
python3 - "$S" "$T" "$RAIZ/sonar/hotspots-revisados.json" <<'PY'
import json, sys, base64, urllib.request, urllib.parse, urllib.error, time, os
S, T, archivo = sys.argv[1:4]
auth = {"Authorization": "Basic " + base64.b64encode(f"{T}:".encode()).decode()}
def llamar(req):
    try:
        return urllib.request.urlopen(req)
    except urllib.error.HTTPError as e:
        print(f"SonarQube respondió {e.code} a {req.full_url}: {e.read().decode(errors='replace')}"); raise
def get(ruta, **q):
    return json.load(llamar(urllib.request.Request(f"{S}{ruta}?{urllib.parse.urlencode(q)}", headers=auth)))
def post(ruta, **datos):
    llamar(urllib.request.Request(f"{S}{ruta}", data=urllib.parse.urlencode(datos).encode(), headers=auth, method="POST"))
def hotspots_todos():
    pagina, todos = 1, []
    while True:
        r = get("/api/hotspots/search", project="gomarket", ps=100, p=pagina)
        todos += r["hotspots"]
        if len(todos) >= r["paging"]["total"] or not r["hotspots"]: return todos
        pagina += 1
revisados = json.load(open(archivo))["revisados"]
hotspots = hotspots_todos()
sin_justificar = []
for h in hotspots:
    ruta = h["component"].split(":", 1)[-1]
    r = next((r for r in revisados if r["regla"] == h["ruleKey"] and ruta.endswith(r["archivo"])), None)
    if r and h["status"] == "TO_REVIEW":
        post("/api/hotspots/change_status", hotspot=h["key"], status="REVIEWED", resolution=r["resolucion"], comment=r["justificacion"])
    elif not r:
        sin_justificar.append(f"{h['ruleKey']} · {ruta}:{h.get('line')} · {h['message']}")
time.sleep(5)  # SonarQube recalcula las medidas tras cambiar el estado de los hotspots
qg = get("/api/qualitygates/project_status", projectKey="gomarket")["projectStatus"]
m = {x["metric"]: x.get("value") for x in get("/api/measures/component", component="gomarket",
     metricKeys="bugs,vulnerabilities,code_smells,security_hotspots,security_hotspots_reviewed,duplicated_lines_density,reliability_rating,security_rating,sqale_rating,ncloc")["component"]["measures"]}
lineas = [f"## SonarQube · Quality Gate «Catedra DAPII»: **{qg['status']}**", "", "| Condición | Valor | Umbral | Estado |", "|---|---|---|---|"]
lineas += [f"| {c['metricKey']} | {c.get('actualValue')} | {c['comparator']} {c['errorThreshold']} | {c['status']} |" for c in qg.get("conditions", [])]
lineas += ["", "| Métrica | Valor |", "|---|---|"] + [f"| {k} | {m[k]} |" for k in sorted(m)]
lineas += ["", f"Security hotspots: {len(hotspots)} · revisados con justificación versionada: {len(hotspots) - len(sin_justificar)}"]
if sin_justificar:
    lineas += ["", "### Hotspots SIN justificar (agregarlos a sonar/hotspots-revisados.json)"] + [f"- {x}" for x in sin_justificar]
issues = get("/api/issues/search", componentKeys="gomarket", types="BUG,VULNERABILITY", ps=100, resolved="false")["issues"]
if issues:
    lineas += ["", "### Bugs y vulnerabilidades abiertos"] + [f"- {i['type']} {i['severity']} {i['rule']} · {i['component'].split(':',1)[-1]}:{i.get('line')} · {i['message']}" for i in issues]
texto = "\n".join(lineas); print(texto)
if os.environ.get("GITHUB_STEP_SUMMARY"): open(os.environ["GITHUB_STEP_SUMMARY"], "a").write(texto + "\n")
sys.exit(0 if qg["status"] == "OK" else 1)
PY
