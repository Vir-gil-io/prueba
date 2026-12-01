#!/bin/sh
# Arranque del contenedor.
# Render entrega la base como DATABASE_URL=postgresql://usuario:clave@host:puerto/base, formato que
# el driver JDBC no acepta. Si no se definió SPRING_DATASOURCE_URL, se construye la URL JDBC con
# host, puerto y base; usuario y contraseña llegan aparte (SPRING_DATASOURCE_USERNAME/PASSWORD).
set -eu

if [ -z "${SPRING_DATASOURCE_URL:-}" ] && [ -n "${DATABASE_URL:-}" ]; then
  SPRING_DATASOURCE_URL="jdbc:postgresql://${DATABASE_URL##*@}"
  export SPRING_DATASOURCE_URL
fi

# shellcheck disable=SC2086 # JAVA_OPTS contiene varias opciones separadas por espacios
exec java ${JAVA_OPTS:-} -jar /app/app.jar
