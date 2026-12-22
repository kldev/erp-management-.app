#!/usr/bin/env bash
# Runs the local database, with --dev also the API and the front end. Keep the commands in line with start.ps1.
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")"

usage() {
    cat <<'USAGE'
Usage: ./start.sh [OPTION]

  (none)        Start the database and create its users
  --dev         Start the database, the API, the made-up outside services and the front end, which reloads after each change
  --seed        Add sample people, customers, suppliers, products with their stock, orders, invoices, and purchases, when --dev has already run once. Data that is already there does not change
  --init-env    Create .env from .env.example, without overwriting
  --ps          Show the containers
  -l, --logs    Follow the logs
  --stop        Stop everything, the data stays
  -c, --clean   Remove the containers together with ALL data
  -h, --help    Show this help
USAGE
}

compose() {
    docker compose --profile dev "$@"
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
    --dev)
        require_env
        compose up -d --wait api web fakes
        echo "The application: http://localhost:3000"
        ;;
    --seed) require_env; compose run --rm seed ;;
    --ps) require_env; compose ps -a ;;
    -l|--logs) require_env; compose logs -f ;;
    --stop) require_env; compose down ;;
    -c|--clean) require_env; compose down -v --remove-orphans ;;
    -h|--help) usage ;;
    "")
        require_env
        compose up -d --wait postgres
        compose run --rm db-roles
        compose ps
        ;;
    *) echo "Unknown option: $1" >&2; usage >&2; exit 1 ;;
esac
