#!/usr/bin/env bash
set -euo pipefail

usage() {
  cat <<'EOF'
Uso:
  scripts/postgres-backup.sh backup [archivo.dump]
  scripts/postgres-backup.sh list
  scripts/postgres-backup.sh restore archivo.dump

Variables opcionales: DB_HOST, DB_PORT, DB_NAME, DB_USERNAME, DB_PASSWORD y
BACKUP_DIR.

restore exige RESTORE_CONFIRM=punto_papel y reemplaza los datos actuales.
EOF
}

project_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
backup_dir="${BACKUP_DIR:-$project_root/.local/backups}"
db_host="${DB_HOST:-localhost}"
db_port="${DB_PORT:-5432}"
db_name="${DB_NAME:-punto_papel}"
db_user="${DB_USERNAME:-punto_papel}"
db_password="${DB_PASSWORD:-}"

if [[ "${1:-}" == "" || "${1:-}" == "-h" || "${1:-}" == "--help" ]]; then
  usage
  exit 0
fi

case "$1" in
  backup)
    command -v pg_dump >/dev/null 2>&1 || { echo "No se encontró pg_dump en PATH." >&2; exit 1; }
    [[ -n "$db_password" ]] || { echo "Configura DB_PASSWORD antes de respaldar." >&2; exit 1; }
    mkdir -p "$backup_dir"
    output="${2:-$backup_dir/${db_name}_$(date +%Y%m%d_%H%M%S).dump}"
    PGPASSWORD="$db_password" pg_dump --format=custom --file="$output" \
      --host="$db_host" --port="$db_port" --username="$db_user" "$db_name"
    echo "Respaldo creado: $output"
    ;;
  list)
    mkdir -p "$backup_dir"
    find "$backup_dir" -maxdepth 1 -type f -name '*.dump' -print | sort
    ;;
  restore)
    command -v pg_restore >/dev/null 2>&1 || { echo "No se encontró pg_restore en PATH." >&2; exit 1; }
    restore_file="${2:-}"
    [[ -f "$restore_file" ]] || { echo "Indica un archivo .dump existente." >&2; exit 1; }
    [[ "${RESTORE_CONFIRM:-}" == "$db_name" ]] || {
      echo "Restaurar reemplaza los datos actuales. Repite con RESTORE_CONFIRM=$db_name." >&2
      exit 1
    }
    [[ -n "$db_password" ]] || { echo "Configura DB_PASSWORD antes de restaurar." >&2; exit 1; }
    PGPASSWORD="$db_password" pg_restore --clean --if-exists --no-owner \
      --host="$db_host" --port="$db_port" --username="$db_user" --dbname="$db_name" "$restore_file"
    echo "Restauración completada desde: $restore_file"
    ;;
  *)
    usage >&2
    exit 2
    ;;
esac
