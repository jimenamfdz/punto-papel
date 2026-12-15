#!/usr/bin/env sh
set -eu

# Render entrega la conexión como postgres://; el driver JDBC necesita jdbc:postgresql://.
if [ -n "${DATABASE_URL:-}" ] && [ -z "${DB_URL:-}" ]; then
  case "$DATABASE_URL" in
    jdbc:*) export DB_URL="$DATABASE_URL" ;;
    postgres://*) export DB_URL="jdbc:postgresql://${DATABASE_URL#postgres://}" ;;
    postgresql://*) export DB_URL="jdbc:postgresql://${DATABASE_URL#postgresql://}" ;;
    *) echo "DATABASE_URL no tiene un esquema PostgreSQL válido." >&2; exit 1 ;;
  esac
fi

exec java -Dserver.port="${PORT:-8080}" -jar /app/app.jar
