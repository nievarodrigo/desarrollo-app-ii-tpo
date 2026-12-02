#!/usr/bin/env bash
#
# GOMARKET con UN solo comando, en una máquina limpia (Linux o macOS, sin sudo):
#
#   ./scripts/levantar.sh
#
# Hace todo lo que haga falta, en orden:
#   1. Java 17+: usa el que haya (JAVA_HOME o java en el PATH). Si no hay, baja un JDK 17
#      portable de Adoptium a .herramientas/ (carpeta del proyecto, ignorada por git).
#   2. WildFly 41: usa WILDFLY_HOME si existe; si no, lo baja y lo descomprime en .herramientas/.
#   3. Compila el WAR con el wrapper de Maven (no hace falta Maven instalado).
#   4. Configura el datasource H2 (base) y la mensajería de Artemis (broker embebido: colas,
#      tópico, reintentos y DLQ) con jboss-cli, sin servidor corriendo. Es idempotente.
#   5. Despliega el WAR y arranca WildFly con standalone-full (JMS habilitado).
#
# La tienda queda en http://localhost:8080/ecommerce/ y la API en /ecommerce/api/v1.
# Se baja con Ctrl+C. Sólo hace falta bash, curl y tar. Primera vez: ~5 min (descargas).
#
# Variables opcionales:
#   JAVA_HOME / WILDFLY_HOME   usar instalaciones propias en vez de las descargadas.
#   GOMARKET_JWT_SECRET        clave de los JWT (32+ caracteres). Si falta se genera una al azar
#                              en .secretos/jwt (ignorado por git): nunca hay secretos en el repo.
#   GOMARKET_IA_PROVEEDOR      "anthropic" (Claude Haiku, necesita ANTHROPIC_API_KEY) o "local"
#                              (Ollama en 127.0.0.1:11434). Sin proveedor, la búsqueda por IA usa
#                              el fallback de reglas y el resto del sistema funciona igual.
#   GOMARKET_SIN_COMPILAR=1    no recompilar (usa target/ecommerce.war).

set -euo pipefail
RAIZ="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
HERRAMIENTAS="$RAIZ/.herramientas"
VERSION_WF="41.0.1.Final"

info() { printf '\033[1;34m[gomarket]\033[0m %s\n' "$*"; }
falla() { printf '\033[1;31m[gomarket]\033[0m %s\n' "$*" >&2; exit 1; }
command -v curl >/dev/null || falla "Hace falta curl."
command -v tar  >/dev/null || falla "Hace falta tar."

# ---------- 1. Java 17+ ----------
version_java() { "$1" -version 2>&1 | awk -F'"' '/version/ {split($2, v, "."); print (v[1] == 1 ? v[2] : v[1]); exit}'; }
java_sirve() { [ -x "$1/bin/java" ] && [ -x "$1/bin/javac" ] && [ "$(version_java "$1/bin/java")" -ge 17 ] 2>/dev/null; }

if [ -n "${JAVA_HOME:-}" ] && java_sirve "$JAVA_HOME"; then
  :
elif java_sirve "$HOME/.local/jdk"; then
  JAVA_HOME="$HOME/.local/jdk"
elif command -v javac >/dev/null && JH="$(dirname "$(dirname "$(readlink -f "$(command -v javac)" 2>/dev/null || command -v javac)")")" && java_sirve "$JH"; then
  JAVA_HOME="$JH"
elif java_sirve "$HERRAMIENTAS/jdk"; then
  JAVA_HOME="$HERRAMIENTAS/jdk"
else
  case "$(uname -s)" in Linux) SO=linux ;; Darwin) SO=mac ;; *) falla "SO no soportado por el script: usá docker compose up (ver README)." ;; esac
  case "$(uname -m)" in x86_64|amd64) ARQ=x64 ;; arm64|aarch64) ARQ=aarch64 ;; *) falla "Arquitectura $(uname -m) no soportada." ;; esac
  info "No encontré Java 17+: bajo un JDK 17 portable (Adoptium) a .herramientas/jdk ..."
  mkdir -p "$HERRAMIENTAS/jdk"
  curl -fsSL --retry 5 --retry-all-errors "https://api.adoptium.net/v3/binary/latest/17/ga/$SO/$ARQ/jdk/hotspot/normal/eclipse" \
    | tar xz -C "$HERRAMIENTAS/jdk" --strip-components=1
  # En macOS el tar trae Contents/Home
  [ -d "$HERRAMIENTAS/jdk/Contents/Home" ] && JAVA_HOME="$HERRAMIENTAS/jdk/Contents/Home" || JAVA_HOME="$HERRAMIENTAS/jdk"
  java_sirve "$JAVA_HOME" || falla "No pude preparar el JDK en $JAVA_HOME."
fi
export JAVA_HOME PATH="$JAVA_HOME/bin:$PATH"
info "Java: $(version_java "$JAVA_HOME/bin/java") en $JAVA_HOME"

# ---------- 2. WildFly ----------
if [ -n "${WILDFLY_HOME:-}" ]; then
  WF="$WILDFLY_HOME"
elif [ -x "$HOME/.local/wildfly/wildfly-$VERSION_WF/bin/standalone.sh" ]; then
  WF="$HOME/.local/wildfly/wildfly-$VERSION_WF"
else
  WF="$HERRAMIENTAS/wildfly-$VERSION_WF"
fi
if [ ! -x "$WF/bin/standalone.sh" ]; then
  [ -n "${WILDFLY_HOME:-}" ] && falla "WILDFLY_HOME=$WILDFLY_HOME no tiene bin/standalone.sh."
  info "No encontré WildFly $VERSION_WF: lo bajo a .herramientas/ (~265 MB) ..."
  mkdir -p "$HERRAMIENTAS"
  curl -fsSL --retry 5 --retry-all-errors "https://github.com/wildfly/wildfly/releases/download/$VERSION_WF/wildfly-$VERSION_WF.tar.gz" \
    | tar xz -C "$HERRAMIENTAS"
fi
info "WildFly: $WF"

# ---------- Secretos (nunca en el repo) ----------
SECRETOS="$RAIZ/.secretos"; mkdir -p "$SECRETOS"; chmod 700 "$SECRETOS"
if [ -z "${GOMARKET_JWT_SECRET:-}" ]; then
  [ -s "$SECRETOS/jwt" ] || { head -c 48 /dev/urandom | base64 | tr -d '\n' > "$SECRETOS/jwt"; chmod 600 "$SECRETOS/jwt"; }
  GOMARKET_JWT_SECRET="$(cat "$SECRETOS/jwt")"
fi
export GOMARKET_JWT_SECRET

if [ "${GOMARKET_IA_PROVEEDOR:-}" = "local" ]; then
  if curl -s -m 2 "${GOMARKET_IA_LOCAL_URL:-http://127.0.0.1:11434}/api/tags" >/dev/null; then
    info "IA: modelo local (Ollama) · ${GOMARKET_IA_LOCAL_MODELO:-qwen2.5:3b}"
  else
    info "AVISO: GOMARKET_IA_PROVEEDOR=local pero Ollama no responde; la búsqueda usará el fallback de reglas."
  fi
fi

# ---------- 3. Compilar ----------
if [ "${GOMARKET_SIN_COMPILAR:-}" != "1" ] || [ ! -f "$RAIZ/target/ecommerce.war" ]; then
  info "Compilando el WAR ..."
  ( cd "$RAIZ" && ./mvnw -q -B -DskipTests package )
fi

# ---------- 4. Base + broker ----------
info "Configurando datasource H2, mensajería (Artemis) y cabeceras de seguridad de Undertow ..."
"$WF/bin/jboss-cli.sh" --file="$RAIZ/scripts/datasource.cli" >/dev/null
"$WF/bin/jboss-cli.sh" --file="$RAIZ/scripts/mensajeria.cli" >/dev/null
"$WF/bin/jboss-cli.sh" --file="$RAIZ/scripts/seguridad.cli" >/dev/null

# ---------- 5. Desplegar y arrancar ----------
rm -f "$WF"/standalone/deployments/ecommerce.war*
cp "$RAIZ/target/ecommerce.war" "$WF/standalone/deployments/"
info "Arrancando WildFly: tienda en http://localhost:8080/ecommerce/  (Ctrl+C para bajar)"
exec "$WF/bin/standalone.sh" -c standalone-full.xml ${GOMARKET_BIND:+-b "$GOMARKET_BIND"}
