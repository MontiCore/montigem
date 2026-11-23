#!/usr/bin/env bash
# Runs an SQL file against the app's database. See ../DEPLOY.md.
#
#   bash run-sql.sh users.sql     # adds the users listed in users.sql
#   bash run-sql.sh offers.sql    # adds the offers listed in offers.sql
#
# The backend keeps loaded objects in memory and would not notice (or would overwrite) changes made
# directly in the database, so it is stopped while the SQL runs and started again afterwards.
# The SQL runs as one transaction: on any error, nothing is changed.

set -euo pipefail
cd "$(dirname "$0")"

if [ $# -ne 1 ]; then
  echo "Usage: bash run-sql.sh <file.sql>    e.g. bash run-sql.sh users.sql" >&2
  exit 1
fi
SQL_FILE=$1
if [ ! -f "$SQL_FILE" ]; then
  echo "$SQL_FILE not found in $(pwd)" >&2
  exit 1
fi

if docker compose version >/dev/null 2>&1; then
  COMPOSE="docker compose"
elif command -v docker-compose >/dev/null 2>&1; then
  COMPOSE="docker-compose"
else
  echo "Neither 'docker compose' nor 'docker-compose' is installed" >&2
  exit 1
fi

# The tables are created by the backend on its first start
if ! $COMPOSE exec -T db psql -U admin -d umlpdb -tAc 'SELECT 1 FROM "offer" LIMIT 1' >/dev/null 2>&1; then
  echo "The database has no tables yet. Run 'bash start.sh' once and wait until the backend has started." >&2
  exit 1
fi

echo "==> Stopping the backend"
$COMPOSE stop backend
# Start it again even if the SQL fails
trap 'echo "==> Starting the backend"; $COMPOSE start backend' EXIT

echo "==> Running $SQL_FILE"
$COMPOSE exec -T db psql -U admin -d umlpdb -v ON_ERROR_STOP=1 < "$SQL_FILE"
