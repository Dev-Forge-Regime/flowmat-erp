#!/bin/sh
# Writes the ERP's database to a file, while the service runs (docs/install.md).
#   deploy/backup.sh <file>        with COMPOSE set to the compose command, if it is not the one below
set -eu
file=${1:?File to write}
compose=${COMPOSE:-docker compose -f $(dirname "$0")/compose.example.yaml --env-file $(dirname "$0")/.env}
umask 077 # It holds customers, prices and bank names.
# Under another name until it is whole and can be read back, so a broken one never looks like a back-up.
trap 'rm -f "$file.part"' EXIT
# shellcheck disable=SC2086 # The command is several words.
$compose exec -T erp-db pg_dump -h 127.0.0.1 -U erp -Fc erp >"$file.part"
# shellcheck disable=SC2086
$compose exec -T erp-db pg_restore -f /dev/null <"$file.part" || { echo "The back-up cannot be read back." >&2; exit 1; }
mv "$file.part" "$file"
echo "Wrote $file ($(wc -c <"$file") bytes)."
