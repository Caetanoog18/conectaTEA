#!/usr/bin/env bash

set -euo pipefail

cd "$(dirname "$0")/../.."

MODE="${1:-standard}"

case "$MODE" in
    smoke)
        BATCH=6
        OBSERVATIONS=3
        ROUNDS=3
        WARMUPS=1
        ;;

    standard)
        BATCH=60
        OBSERVATIONS=10
        ROUNDS=9
        WARMUPS=2
        ;;

    heavy)
        BATCH=60
        OBSERVATIONS=20
        ROUNDS=9
        WARMUPS=2
        ;;

    *)
        echo "Uso: bash performance/reports/benchmark.sh [smoke|standard|heavy]"
        exit 2
        ;;
esac

RESULTS="performance/reports/results"

mkdir -p "$RESULTS"

STAMP=$(date -u +%Y%m%d-%H%M%S-%N)

OUTPUT="$PWD/$RESULTS/pdf-$MODE-$STAMP.csv"

LOG="$PWD/$RESULTS/pdf-$MODE-$STAMP.log"

echo "Mode: $MODE"
echo "Batch: $BATCH"
echo "Observations: $OBSERVATIONS"
echo "Rounds: $ROUNDS"
echo "Warmups: $WARMUPS"
echo "Output: $OUTPUT"

{
    echo "Git revision: $(git rev-parse HEAD)"
    echo "UTC: $(date -u --iso-8601=seconds)"
    echo "Processors: $(nproc)"
    echo "Mode: $MODE"
    echo "Batch: $BATCH"
    echo "Observations: $OBSERVATIONS"
    echo "Rounds: $ROUNDS"
    echo "Warmups: $WARMUPS"
    git status --short
    java -version
} > "$LOG" 2>&1

./mvnw \
    -B \
    -ntp \
    -Dtest=PdfPerformanceBenchmarkTest \
    -Dpdf.benchmark=true \
    -Dpdf.batch="$BATCH" \
    -Dpdf.observations="$OBSERVATIONS" \
    -Dpdf.rounds="$ROUNDS" \
    -Dpdf.warmups="$WARMUPS" \
    -Dpdf.output="$OUTPUT" \
    -DargLine="-Xms512m -Xmx2g" \
    test 2>&1 | tee -a "$LOG"

test -s "$OUTPUT"

EXPECTED=$((ROUNDS * 3 + 1))
ACTUAL=$(wc -l < "$OUTPUT")

if [[ "$ACTUAL" -ne "$EXPECTED" ]]; then
    echo "Quantidade inesperada de registros."
    exit 1
fi

echo
echo "Benchmark concluído."
echo "$OUTPUT"
