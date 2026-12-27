#!/bin/sh
# Runs on the server: switches the app to an image tag and restarts what changed.
# CI runs it after each push to main. To roll back by hand: sh deploy.sh <older commit sha>
set -eu
cd "$(dirname "$0")"

tag="${1:?usage: deploy.sh <image tag>}"
previous=$(sed -n 's/^PRICEWATCH_TAG=//p' .env)

# Kept in .env, so a plain `docker compose up -d` or a reboot runs the same version.
set_tag() {
  sed -i '/^PRICEWATCH_TAG=/d' .env
  echo "PRICEWATCH_TAG=$1" >> .env
}

start() {
  docker compose pull --quiet app
  docker compose up -d --wait --wait-timeout 180 --remove-orphans
}

set_tag "$tag"
if ! start; then
  echo "The new version did not turn healthy. Going back to ${previous:-main}." >&2
  docker compose logs --tail 50 app >&2
  set_tag "${previous:-main}"
  start
  exit 1
fi

# Compose doesn't notice a changed Caddyfile, since it's a mounted file.
docker compose exec -T caddy caddy reload --config /etc/caddy/Caddyfile

# Keeps a week of old images for quick rollbacks. Older ones can be pulled again.
docker image prune -af --filter until=168h > /dev/null
echo "Running $tag"
