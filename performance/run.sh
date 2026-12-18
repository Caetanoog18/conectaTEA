set -euo pipefail

cd "$(dirname "$0")"

mkdir -p results

export WEB_PORT="${1:-8090}"
export PAGE_NUMBER="${2:-0}"

label="${3:-baseline}"

if [[ ! "$PAGE_NUMBER" =~ ^[0-9]+$ ]]; then
    echo "Invalid page number"
    exit 1
fi

if [[ ! "$label" =~ ^[a-zA-Z0-9_-]+$ ]]; then
    echo "Invalid benchmark label"
    exit 1
fi

read -rp "Institution ID: " INSTITUTION_ID
read -rp "Test email: " TEST_EMAIL
read -rsp "Test password: " TEST_PASSWORD

echo

export INSTITUTION_ID
export TEST_EMAIL
export TEST_PASSWORD

run_test() {
    local users="$1"
    local duration="$2"
    local result="$3"

    docker run --rm -i --network host \
        -e WEB_PORT \
        -e PAGE_NUMBER \
        -e INSTITUTION_ID \
        -e TEST_EMAIL \
        -e TEST_PASSWORD \
        -e VUS="$users" \
        -e DURATION="$duration" \
        grafana/k6:1.0.0 run --quiet - \
        < students.js 2>&1 |
        tee "results/$result.txt"
}

batch="$(date +%Y%m%d-%H%M%S)-$label-page-$PAGE_NUMBER"

git rev-parse HEAD > "results/$batch-commit.txt"

git status --short > "results/$batch-status.txt"

run_test 1 10s "$batch-warmup"

for round in 1 2 3; do
    run_test 5 30s "$batch-round-$round"
done

unset TEST_PASSWORD
unset TEST_EMAIL
unset INSTITUTION_ID