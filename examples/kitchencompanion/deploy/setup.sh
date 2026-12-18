#!/usr/bin/env bash
# Creates the file ".env" with the settings and secrets that docker-compose.yml needs. See ../DEPLOY.md.
#
#   bash setup.sh
#
# First run: asks for the app's address and the admin password and generates a random database password.
# Later runs: change the address and/or the admin password. The database password is kept, because
# Postgres only reads it when it creates the database; changing it afterwards would lock the backend out.
# Run start.sh afterwards to apply the changes.

set -euo pipefail
cd "$(dirname "$0")"

ENV_FILE=.env

# Reads a value from an existing .env (values are stored in single quotes)
read_existing() {
  if [ -f "$ENV_FILE" ]; then
    grep "^$1=" "$ENV_FILE" | head -n 1 | cut -d= -f2- | sed "s/^'//; s/'\$//" || true
  fi
}

DB_PASSWORD=$(read_existing DB_PASSWORD)
SERVER_URL=$(read_existing SERVER_URL)
ADMIN_PW_HASH=$(read_existing ADMIN_PW_HASH)

# --- Database password: generate once, never change -------------------------------------------
if [ -z "$DB_PASSWORD" ]; then
  if [ -e db_data ]; then
    echo "The database folder db_data already exists, but .env has no DB_PASSWORD." >&2
    echo "Restore the old .env, or delete db_data (this DELETES ALL DATA) and run setup.sh again." >&2
    exit 1
  fi
  DB_PASSWORD=$(openssl rand -hex 24)
  echo "Generated a random database password."
else
  echo "Keeping the existing database password."
fi

# --- Address of the app --------------------------------------------------------------------------
DEFAULT_URL=${SERVER_URL:-http://$(hostname -I | awk '{print $1}')}
echo
echo "Address under which the app is opened in the browser, exactly as typed there."
read -rp "Address [$DEFAULT_URL]: " INPUT_URL
SERVER_URL=${INPUT_URL:-$DEFAULT_URL}
case "$SERVER_URL" in
  http://*|https://*) ;;
  *) SERVER_URL="http://$SERVER_URL" ;;
esac
SERVER_URL=${SERVER_URL%/}   # no trailing slash, or the backend rejects the browser's websocket

# --- Admin password --------------------------------------------------------------------------------
echo
if [ -n "$ADMIN_PW_HASH" ]; then
  read -rp "Change the admin password? [y/N]: " CHANGE
  case "$CHANGE" in y|Y|yes|Yes) ADMIN_PW_HASH="" ;; esac
fi

if [ -z "$ADMIN_PW_HASH" ]; then
  while true; do
    read -rsp "New admin password: " PW1; echo
    read -rsp "Repeat admin password: " PW2; echo
    if [ -z "$PW1" ]; then
      echo "The password must not be empty."
    elif [ "$PW1" != "$PW2" ]; then
      echo "The passwords don't match, try again."
    else
      break
    fi
  done
  echo "Creating the password hash..."
  # htpasswd prints ":<hash>" for the empty user name; strip the ":" and line endings
  ADMIN_PW_HASH=$(printf '%s' "$PW1" | docker run --rm -i httpd:2.4-alpine htpasswd -niBC 10 "" | tr -d '\r\n')
  ADMIN_PW_HASH=${ADMIN_PW_HASH#:}
  unset PW1 PW2
  case "$ADMIN_PW_HASH" in
    '$2'*) ;;
    *) echo "Creating the password hash failed." >&2; exit 1 ;;
  esac
fi

# --- Write .env (readable only by you; single quotes keep the $ in the hash literal) ---------------
umask 077
cat > "$ENV_FILE" <<EOF
# Created by setup.sh - do not commit. Re-run setup.sh to change the address or the admin password.
SERVER_URL='$SERVER_URL'
DB_PASSWORD='$DB_PASSWORD'
ADMIN_PW_HASH='$ADMIN_PW_HASH'
EOF
chmod 600 "$ENV_FILE"

echo
echo "Saved to $(pwd)/$ENV_FILE"
echo "Now run:  bash start.sh"
echo "Then open $SERVER_URL in the browser."
