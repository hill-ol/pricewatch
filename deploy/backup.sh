#!/bin/sh
# One database backup, kept with the 6 before it. The backup service runs it nightly.
# By hand, e.g. before something risky: docker compose exec backup sh /backup.sh
set -eu
umask 077
cd /backups

rm -f ./*.partial
name="pricewatch-$(date -u +%Y-%m-%dT%H%M%S).dump"
# A temporary name until it finishes, so a failed dump never counts as a backup.
pg_dump --format=custom --file="$name.partial"
mv "$name.partial" "$name"

# Counts files rather than days, so if dumps start failing the last good ones stay.
ls -1t pricewatch-*.dump | tail -n +8 | xargs -r rm --
echo "Backed up to $name"
