#!/usr/bin/env bash
# Nombre anterior del script de arranque: se conserva para no romper guiones y documentos viejos.
# Todo el trabajo (incluida la descarga de JDK y WildFly si faltan) lo hace scripts/levantar.sh.
exec "$(dirname "${BASH_SOURCE[0]}")/levantar.sh" "$@"
