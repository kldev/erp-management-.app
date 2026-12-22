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
  --perf        REPLACE the whole database with a large made-up one for measuring performance, when --dev has already run once.
                All data in it is lost. The administrator stays the same. For a small one again: --clean, --dev, --seed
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

# The old database works until the new one is ready, so a failure changes nothing.
replace_with_perf() {
    local name="${DB_NAME:-$(sed -n 's/^DB_NAME=//p' .env | tr -d '\r')}"
    name="${name:-erp}"
    local new="${name}_new"
    admin() { compose exec -T postgres "$@" </dev/null; }

    compose up -d --wait postgres
    admin dropdb -U postgres --if-exists --force "$new"
    compose run --rm -e DB_NAME="$new" db-roles
    # In the container of the API, so Java is not needed here. The program is built outside the sources.
    compose run --rm --no-deps -e PERF_DB_NAME="$new" -w /erp/erp.perf \
        -v "$PWD/../erp.perf:/erp/erp.perf" -v /erp/erp.perf/target -v "$PWD/.env:/erp/infrastructure/.env:ro" \
        api sh -c "sh mvnw --batch-mode -q -DskipTests package && exec java -jar target/erp-perf.jar"

    compose stop api
    admin dropdb -U postgres --if-exists --force "$name"
    admin psql -U postgres -v ON_ERROR_STOP=1 -c "alter database $new rename to $name"
    compose restart web fakes
    compose up -d --wait api web fakes
    echo "The database $name is now the large one. The application: http://localhost:3000"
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
    --perf) require_env; replace_with_perf ;;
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
