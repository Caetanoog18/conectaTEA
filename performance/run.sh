set -euo pipefail

cd "$(dirname "$0")"
mkdir -p results

export WEB_PORT="${1:-8088}"
read -rp "Test email: " TEST_EMAIL
read -rsp "Test password: " TEST_PASSWORD
echo
export TEST_EMAIL TEST_PASSWORD

run_test() {
  local users="$1"
  local duration="$2"
  local label="$3"

  docker run --rm -i --network host \
    -e WEB_PORT -e TEST_EMAIL -e TEST_PASSWORD \
    -e VUS="$users" -e DURATION="$duration" \
    grafana/k6:1.0.0 run --quiet - < students.js 2>&1 |
    tee "results/$label.txt"
}

batch="$(date +%Y%m%d-%H%M%S)"
git rev-parse HEAD > "results/$batch-commit.txt"
run_test 1 10s "$batch-warmup"

for round in 1 2 3; do
  run_test 5 30s "$batch-round-$round"
done