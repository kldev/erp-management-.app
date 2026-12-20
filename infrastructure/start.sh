#!/usr/bin/env bash
# Runs the local database. Keep the commands in line with start.ps1.
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")"

usage() {
    cat <<'USAGE'
Usage: ./start.sh [OPTION]

  (none)        Start the database and create its users
  --init-env    Create .env from .env.example, without overwriting
  --ps          Show the containers
  -l, --logs    Follow the database log
  --stop        Stop the database, the data stays
  -c, --clean   Remove the containers together with ALL data
  -h, --help    Show this help
USAGE
}

require_env() {
    if [ ! -f .env ]; then
        echo "Missing .env. Run: ./start.sh --init-env" >&2
        exit 1
    fi
}

case "${1:-}" in
    --init-env)
        if [ -f .env ]; then
            echo ".env already exists, not overwriting."
        else
            cp .env.example .env
            echo ".env created from .env.example."
        fi
        ;;
    --ps) require_env; docker compose ps -a ;;
    -l|--logs) require_env; docker compose logs -f postgres ;;
    --stop) require_env; docker compose down ;;
    -c|--clean) require_env; docker compose down -v --remove-orphans ;;
    -h|--help) usage ;;
    "")
        require_env
        docker compose up -d --wait postgres
        docker compose run --rm db-roles
        docker compose ps
        ;;
    *) echo "Unknown option: $1" >&2; usage >&2; exit 1 ;;
esac
