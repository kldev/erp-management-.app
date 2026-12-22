#!/usr/bin/env bash
# Runs the demo: the whole system from images, with sample data. Keep the commands in line with start.ps1.
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")"

usage() {
    cat <<'USAGE'
Usage: ./start.sh [OPTION]

  (none)        Build and start everything, with sample data. Run again, it changes nothing in the data
  --perf        The same with a large made-up database instead: 100,000 invoices and 500,000 products
  --ps          Show the containers
  -l, --logs    Follow the logs
  --stop        Stop everything, the data stays
  -c, --clean   Remove the containers together with ALL data of the demo
  -h, --help    Show this help

Only Docker is needed. The settings are in .env, made from .env.example at the first start.
USAGE
}

compose() {
    docker compose --profile seed --profile perf --profile load "$@"
}

ensure_env() {
    if [ ! -f .env ]; then
        cp .env.example .env
        echo ".env created from .env.example."
    fi
}

sql() {
    compose exec -T postgres psql -U postgres -d erp -v ON_ERROR_STOP=1 -tAc "$1" </dev/null
}

# Tells the databases apart: none yet, the sample one, or the large one.
data() {
    if [ -z "$(sql "select to_regclass('app.products')")" ]; then
        echo none
    else
        sql "select case count(*) when 0 then 'none' when 1001 then 'large' else 'sample' end
             from (select from app.products limit 1001) product"
    fi
}

start() {
    local wanted="$1" found
    ensure_env
    compose build
    compose up -d --wait postgres
    compose run --rm db-roles
    found="$(data)"

    if [ "$wanted" = large ] && [ "$found" = sample ]; then
        echo "The demo already has the sample data. To remove it and fill the large database: ./start.sh --clean, then ./start.sh --perf" >&2
        exit 1
    fi
    # Before the API, which would add the first account, and the program accepts only an empty database.
    if [ "$wanted" = large ] && [ "$found" = none ]; then
        compose run --rm perf
        found=large
    fi
    compose up -d --wait api web fakes
    if [ "$found" != large ]; then
        compose run --rm seed
    fi

    local email
    email="$(sed -n 's/^ERP_ADMIN_EMAIL=//p' .env | tr -d '\r' | tail -n 1)"
    echo
    echo "The demo is ready, with the $([ "$found" = large ] && echo large || echo sample) data: http://localhost:$(compose port web 3000 | sed 's/.*://')"
    echo "Sign in as ${email:-admin@local.io}. The password is ERP_ADMIN_PASSWORD in showcase/.env."
}

case "${1:-}" in
    "") start sample ;;
    --perf) start large ;;
    --ps) ensure_env; compose ps -a ;;
    -l|--logs) ensure_env; compose logs -f ;;
    --stop) ensure_env; compose down ;;
    -c|--clean) ensure_env; compose down -v --remove-orphans ;;
    -h|--help) usage ;;
    *) echo "Unknown option: $1" >&2; usage >&2; exit 1 ;;
esac
