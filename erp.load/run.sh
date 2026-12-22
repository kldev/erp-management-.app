#!/usr/bin/env bash
# Measures the demo with the large database. Keep the commands in line with run.ps1.
set -euo pipefail

cd "$(dirname "${BASH_SOURCE[0]}")/../showcase"

usage() {
    cat <<'USAGE'
Usage: ./run.sh [SCENARIO]

  workday       100 people of every role on an ordinary day (default)
  same-goods    100 sellers want the same five products, more than there are
  too-many      1000 requests a second more join an ordinary day, and then they go away
  --check       Only check that the data is right
  -h, --help    Show this help

Needs the demo with the large database: ../showcase/start.sh --perf
Every measurement adds orders and invoices. To start again from the same data, remove the demo and fill it again.
Settings, as environment variables: PEOPLE, CROWD (requests a second), and in seconds PAUSE,
WARM_UP and DURATION.
USAGE
}

# Always the project of the demo, so a measurement never writes to another database.
compose() {
    docker compose --profile load "$@"
}

check_data() {
    compose exec -T postgres psql -q -U postgres -d erp <../erp.load/check.sql
}

# Processor time and the clock of the container in seconds, and memory in MB without the file cache.
usage_of() {
    compose exec -T "$1" cat /sys/fs/cgroup/cpu.stat /sys/fs/cgroup/memory.current /sys/fs/cgroup/memory.stat /proc/uptime </dev/null |
        awk '$1 == "usage_usec" { cpu = $2 / 1e6 } $1 == "inactive_file" { cache = $2 }
             NF == 1 { memory = $1 } NF == 2 && $1 ~ /\./ { clock = $1 }
             END { printf "%.3f %.2f %.0f\n", cpu, clock, (memory - cache) / 1048576 }'
}

# When each container has started, so another answer after a measurement means a restart.
started() {
    local service
    for service in api postgres web fakes; do
        docker inspect -f '{{.Name}} {{.State.StartedAt}}' "$(compose ps -q "$service")"
    done
}

measure() {
    local scenario="$1" warm_up="${WARM_UP:-10}" duration="${DURATION:-60}" name=erp-showcase-load
    local services=(api postgres web fakes) before=() used="" i code running

    docker rm -f "$name" >/dev/null 2>&1 || true
    running="$(started)"
    compose --progress quiet run -d --name "$name" load run --quiet "/scripts/$scenario.js" >/dev/null
    trap "docker rm -f $name >/dev/null 2>&1 || true" EXIT

    echo "Signing in..."
    until docker logs "$name" 2>&1 | grep "People are signed in" >/dev/null; do
        if [ "$(docker inspect -f '{{.State.Running}}' "$name")" != true ]; then
            docker logs "$name" >&2
            exit 1
        fi
        sleep 0.5
    done
    echo "Warming up for $warm_up s, then measuring for $duration s..."
    sleep "$warm_up"
    for i in "${!services[@]}"; do
        before[i]="$(usage_of "${services[i]}")"
    done
    # Two seconds less, so that the second reading still falls into the measured time.
    sleep "$((duration - 2))"
    for i in "${!services[@]}"; do
        used+="$(echo "${before[i]} $(usage_of "${services[i]}")" | awk -v name="${services[i]}" \
            '{ printf "%-10s %6.2f vCPU %6d MB", name, ($4 - $1) / ($5 - $2), $6 }')"$'\n'
    done

    code="$(docker wait "$name")"
    docker logs "$name" 2>&1 | grep -v "People are signed in"
    printf '\n%s\n' "$used"
    check_data
    if [ "$(started)" != "$running" ]; then
        echo "A container has restarted during the measurement." >&2
        exit 1
    fi
    # Not zero, when a limit of the scenario was exceeded.
    [ "$code" = 0 ] || exit "$code"
}

require_large_demo() {
    if [ ! -f .env ] || [ -z "$(compose ps -q --status running api)" ]; then
        echo "The demo is not running. Start it with: ../showcase/start.sh --perf" >&2
        exit 1
    fi
    if [ "$(compose exec -T postgres psql -U postgres -d erp -tAc \
        "select count(*) > 1000 from (select from app.products limit 1001) product" </dev/null)" != t ]; then
        echo "The demo has the sample data, and a measurement needs the large database." >&2
        echo "To remove it and fill the large one: ../showcase/start.sh --clean, then ../showcase/start.sh --perf" >&2
        exit 1
    fi
}

case "${1:-workday}" in
    workday | same-goods | too-many) require_large_demo; measure "${1:-workday}" ;;
    --check) require_large_demo; check_data ;;
    -h|--help) usage ;;
    *) echo "Unknown scenario: $1" >&2; usage >&2; exit 1 ;;
esac
