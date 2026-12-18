#!/usr/bin/env bash
# Pulls the latest Kitchen Companion images from the GitLab registry and (re)starts the app.
# Use it for the first start and for every update. See DEPLOY.md.
#
# Put this file next to docker-compose.yml on the VM and run:   bash start.sh
# Requires, once before:  docker login -u <GITLAB_DEPLOY_TOKENNAME> registry.git.nrw
#                         bash setup.sh

set -euo pipefail

# Run from the folder of this script, where docker-compose.yml lives
cd "$(dirname "$0")"

if [ ! -f docker-compose.yml ]; then
  echo "docker-compose.yml not found in $(pwd)" >&2
  exit 1
fi
if [ ! -f .env ]; then
  echo ".env not found in $(pwd) - run 'bash setup.sh' first" >&2
  exit 1
fi

# Use "docker compose" (current) or fall back to the standalone "docker-compose"
if docker compose version >/dev/null 2>&1; then
  COMPOSE="docker compose"
elif command -v docker-compose >/dev/null 2>&1; then
  COMPOSE="docker-compose"
else
  echo "Neither 'docker compose' nor 'docker-compose' is installed" >&2
  exit 1
fi

echo "==> Pulling images"
docker pull registry.git.nrw/monticore/umlp-anwendungen/montigem-pipeline/kitchencompanion_backend:latest
docker pull registry.git.nrw/monticore/umlp-anwendungen/montigem-pipeline/kitchencompanion_frontend:latest

echo "==> Restarting containers"
$COMPOSE down
$COMPOSE create --force-recreate --no-build
$COMPOSE up --no-recreate --no-build --detach

echo "==> Status"
$COMPOSE ps
echo
echo "Follow the backend startup with:  $COMPOSE logs -f backend"
