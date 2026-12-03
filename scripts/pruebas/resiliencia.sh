#!/usr/bin/env bash
#
# Resiliencia de la mensajería con verificaciones (criterios de testing, eje C). Falla (exit ≠ 0)
# si algo no se cumple. Lo corre la CI y se puede correr a mano con WildFly levantado:
#
#   ./scripts/pruebas/resiliencia.sh
#
# Escenarios:
#   R1  Se apaga el broker (kill -9 de WildFly, Artemis embebido) con pedidos en la cola y se vuelve a
#       levantar: no se pierde ninguno, todos llegan a PROCESADO solos, y el reintento con la misma
#       Idempotency-Key sigue devolviendo el mismo pedido.
#   R2  Mensaje inválido: 3 entregas fallidas → ProcesarPedidoDLQ, visible en /admin/mensajeria/dlq.
#   R3  Reinicio con el mensaje ya en la DLQ: el ADMIN lo sigue viendo y lo encuentra para reprocesar (DEF-21).
set -uo pipefail
RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
A="${API:-http://localhost:8080/ecommerce/api/v1}"
SALIDA="$RAIZ/reportes"; mkdir -p "$SALIDA"; INFORME="$SALIDA/resiliencia.txt"; : > "$INFORME"
for wf in "${WILDFLY_HOME:-}" "$RAIZ/.herramientas/wildfly-41.0.1.Final" "$HOME/.local/wildfly/wildfly-41.0.1.Final"; do
  [ -n "$wf" ] && [ -x "$wf/bin/jboss-cli.sh" ] && { WF="$wf"; break; }; done
for jh in "${JAVA_HOME:-}" "$RAIZ/.herramientas/jdk" "$HOME/.local/jdk"; do
  [ -n "$jh" ] && [ -x "$jh/bin/java" ] && { export JAVA_HOME="$jh"; break; }; done
FALLAS=0
log() { echo "$*" | tee -a "$INFORME"; }
ok()  { log "  ✅ $*"; }
mal() { log "  ❌ $*"; FALLAS=$((FALLAS + 1)); }
token() { curl -s -X POST "$A/auth/login" -H 'Content-Type: application/json' -d "{\"email\":\"$1\",\"clave\":\"$2\"}" \
  | python3 -c 'import sys,json;print(json.load(sys.stdin)["token"])'; }
estado() { curl -s "$A/pedidos/$1" -H "Authorization: Bearer $C" | python3 -c 'import sys,json;print(json.load(sys.stdin).get("estado"))' 2>/dev/null; }
esperar_salud() { for _ in $(seq 1 150); do curl -sf "$A/salud" >/dev/null && return 0; sleep 2; done; return 1; }

curl -sf "$A/salud" >/dev/null || { echo "No hay servidor en $A"; exit 1; }
C=$(token cliente@gomarket.com.ar cliente123); AD=$(token admin@gomarket.com.ar admin123)

log "== R1 · broker caído con pedidos en la cola ($(date -Is))"
CUENTA="resiliencia-$(date +%s)@correo.com"
curl -s -o /dev/null -X POST "$A/auth/registro" -H 'Content-Type: application/json' \
  -d "{\"nombre\":\"Resiliencia\",\"email\":\"$CUENTA\",\"clave\":\"clave-larga-123\"}" && log "  cuenta nueva registrada antes de la caída: $CUENTA"
"$WF/bin/jboss-cli.sh" -c --command="/deployment=ecommerce.war/subsystem=ejb3/message-driven-bean=ProcesarPedidoMDB:stop-delivery" >/dev/null \
  && log "  consumidor frenado (stop-delivery): los mensajes quedan en ProcesarPedidoQueue"
IDS=(); CLAVE=$(python3 -c 'import uuid;print(uuid.uuid4())')
for i in 1 2 3; do
  K=$([ "$i" = 1 ] && echo "$CLAVE" || python3 -c 'import uuid;print(uuid.uuid4())')
  ID=$(curl -s -X POST "$A/pedidos" -H "Authorization: Bearer $C" -H "Idempotency-Key: $K" -H 'Content-Type: application/json' \
       -d "{\"items\":[{\"idProducto\":$i,\"cantidad\":1}]}" | python3 -c 'import sys,json;print(json.load(sys.stdin)["id"])')
  IDS+=("$ID"); log "  pedido $ID → $(estado "$ID")"
done
sleep 2
for ID in "${IDS[@]}"; do [ "$(estado "$ID")" = "PENDIENTE" ] || mal "$ID debería seguir PENDIENTE con el consumidor frenado"; done

log "  kill -9 de WildFly (se cae el broker Artemis embebido con 3 mensajes sin consumir)"
pkill -9 -f jboss-modules.jar; sleep 3
pgrep -f jboss-modules.jar >/dev/null && mal "WildFly sigue vivo" || ok "servidor y broker caídos"
INICIO=$(date +%s)
GOMARKET_SIN_COMPILAR=1 nohup "$RAIZ/scripts/levantar.sh" >> "$RAIZ/wildfly.log" 2>&1 &
esperar_salud && ok "volvió en $(( $(date +%s) - INICIO )) s" || { mal "no volvió"; exit 1; }

for ID in "${IDS[@]}"; do
  for _ in $(seq 1 30); do [ "$(estado "$ID")" = "PROCESADO" ] && break; sleep 1; done
  E=$(estado "$ID"); [ "$E" = "PROCESADO" ] && ok "$ID → PROCESADO (el mensaje persistente sobrevivió)" || mal "$ID quedó en $E"
done
R=$(curl -s -i -X POST "$A/pedidos" -H "Authorization: Bearer $C" -H "Idempotency-Key: $CLAVE" -H 'Content-Type: application/json' \
     -d '{"items":[{"idProducto":1,"cantidad":1}]}')
echo "$R" | grep -qi "idempotent-replayed: true" && echo "$R" | tail -1 | grep -q "${IDS[0]}" \
  && ok "reintento con la misma Idempotency-Key tras el reinicio → mismo pedido, sin duplicar" \
  || mal "el reintento creó otro pedido o no marcó Idempotent-Replayed"

[ -n "$(token "$CUENTA" clave-larga-123 2>/dev/null)" ] && ok "la cuenta registrada antes del kill -9 sigue ingresando (usuarios en la base, V5)" \
  || mal "la cuenta registrada antes de la caída se perdió"

log "== R2 · mensaje veneno → DLQ"
if [ -f "$WF/bin/client/jboss-client.jar" ]; then
  SECRETOS="$RAIZ/.secretos"; mkdir -p "$SECRETOS"
  [ -s "$SECRETOS/jms" ] || { head -c 18 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' > "$SECRETOS/jms"; chmod 600 "$SECRETOS/jms"; }
  CLAVE_JMS="$(cat "$SECRETOS/jms")"
  sed -i '/^demo-jms=/d' "$WF/standalone/configuration/application-users.properties" "$WF/standalone/configuration/application-roles.properties"
  "$WF/bin/add-user.sh" -a -u demo-jms -p "$CLAVE_JMS" -g guest -s >/dev/null 2>&1 || true
  ANTES=$(curl -s "$A/admin/mensajeria/dlq" -H "Authorization: Bearer $AD" | python3 -c 'import sys,json;print(len(json.load(sys.stdin)))')
  "$JAVA_HOME/bin/java" -Dusuario=demo-jms -Dclave="$CLAVE_JMS" -cp "$WF/bin/client/jboss-client.jar" "$RAIZ/scripts/EnviarMensajeInvalido.java" 2>/dev/null | grep -i enviado | tee -a "$INFORME"
  for _ in $(seq 1 30); do
    DESPUES=$(curl -s "$A/admin/mensajeria/dlq" -H "Authorization: Bearer $AD" | python3 -c 'import sys,json;print(len(json.load(sys.stdin)))')
    [ "$DESPUES" -gt "$ANTES" ] && break; sleep 1
  done
  [ "$DESPUES" -gt "$ANTES" ] && ok "tras 3 entregas fallidas el mensaje está en la DLQ ($DESPUES en total)" || mal "el mensaje inválido no llegó a la DLQ"
  grep -c "Falló el procesamiento del mensaje de pedido" "$RAIZ/wildfly.log" 2>/dev/null | sed 's/^/  reintentos registrados en el log: /' | tee -a "$INFORME"

  log "== R3 · la DLQ sobrevive a un reinicio (DEF-21)"
  pkill -9 -f jboss-modules.jar; sleep 3
  GOMARKET_SIN_COMPILAR=1 nohup "$RAIZ/scripts/levantar.sh" >> "$RAIZ/wildfly.log" 2>&1 &
  esperar_salud && ok "servidor reiniciado con el mensaje ya en la DLQ" || { mal "no volvió"; exit 1; }
  AD=$(token admin@gomarket.com.ar admin123)
  TRAS=$(curl -s "$A/admin/mensajeria/dlq" -H "Authorization: Bearer $AD" | python3 -c 'import sys,json;print(len(json.load(sys.stdin)))')
  [ "$TRAS" -ge "$DESPUES" ] && ok "el ADMIN sigue viendo los $TRAS mensajes de la DLQ después del reinicio (buzón en H2, V7)" \
    || mal "la DLQ quedó con $TRAS mensajes tras el reinicio (antes: $DESPUES)"
  ID_MUERTO=$(curl -s "$A/admin/mensajeria/dlq" -H "Authorization: Bearer $AD" | python3 -c 'import sys,json;print(json.load(sys.stdin)[0]["idMensaje"])')
  COD=$(curl -s -o /dev/null -w '%{http_code}' -X POST "$A/admin/mensajeria/dlq/$ID_MUERTO/reprocesar" -H "Authorization: Bearer $AD")
  [ "$COD" = "422" ] && ok "reprocesar el mensaje veneno tras el reinicio → 422 (no trae un pedido); el registro se encontró" \
    || mal "reprocesar tras el reinicio respondió $COD (se esperaba 422: el registro tiene que existir)"
else
  mal "no encuentro jboss-client.jar en $WF"
fi

log "== Resultado: $([ $FALLAS = 0 ] && echo 'TODO OK' || echo "$FALLAS falla(s)")"
exit $FALLAS
