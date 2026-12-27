#!/bin/sh
# Replaces the database with a backup. From this folder: sh restore.sh <file in backups/>
# ls backups/ (with sudo) lists them, newest last.
set -eu
cd "$(dirname "$0")"
file="${1:?usage: restore.sh <backup file name>}"

# Stopped first, so nothing writes while the data is swapped.
docker compose stop app
# One transaction: if anything fails, the database is left exactly as it was.
if docker compose exec -T backup pg_restore --clean --if-exists --no-owner \
    --single-transaction --dbname=pricewatch "/backups/$(basename "$file")"; then
  echo "Restored $file"
  status=0
else
  echo "The restore failed. The database is unchanged." >&2
  status=1
fi
docker compose up -d --wait app
exit $status
