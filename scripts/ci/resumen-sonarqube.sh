#!/usr/bin/env bash
# Imprime en Markdown el estado del Quality Gate y las métricas principales del análisis.
set -uo pipefail
S="${SONAR_URL:-http://localhost:9000}"; T="$1"
curl -s -u "$T:" "$S/api/qualitygates/project_status?projectKey=gomarket" > /tmp/qg.json
curl -s -u "$T:" "$S/api/measures/component?component=gomarket&metricKeys=bugs,vulnerabilities,code_smells,security_hotspots,security_hotspots_reviewed,duplicated_lines_density,coverage,reliability_rating,security_rating,sqale_rating,ncloc,blocker_violations,critical_violations" > /tmp/medidas.json
curl -s -u "$T:" "$S/api/hotspots/search?projectKey=gomarket&ps=100" > /tmp/hotspots.json
python3 - <<'PY'
import json
qg = json.load(open('/tmp/qg.json')).get('projectStatus', {})
print(f"## SonarQube · Quality Gate: **{qg.get('status', '?')}**\n")
print("| Condición | Valor | Umbral | Estado |\n|---|---|---|---|")
for c in qg.get('conditions', []):
    print(f"| {c['metricKey']} | {c.get('actualValue')} | {c['comparator']} {c['errorThreshold']} | {c['status']} |")
m = {x['metric']: x.get('value') for x in json.load(open('/tmp/medidas.json')).get('component', {}).get('measures', [])}
print("\n| Métrica | Valor |\n|---|---|")
for k in sorted(m): print(f"| {k} | {m[k]} |")
hs = json.load(open('/tmp/hotspots.json')).get('hotspots', [])
if hs:
    print("\n### Security hotspots\n| Regla | Archivo | Línea | Estado |\n|---|---|---|---|")
    for h in hs: print(f"| {h['ruleKey']} | {h['component'].split(':')[-1]} | {h.get('line')} | {h['status']} {h.get('resolution','')} |")
PY
