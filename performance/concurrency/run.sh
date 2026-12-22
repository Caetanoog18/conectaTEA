#!/usr/bin/env bash

set -euo pipefail

cd "$(dirname "$0")"

mkdir -p results

timestamp=$(date +%Y%m%d-%H%M%S)

output="results/benchmark-${timestamp}.csv"

environment="results/environment-${timestamp}.txt"

{
    echo "ConectaTEA concurrency benchmark"

    date --iso-8601=seconds

    git rev-parse HEAD

    java -version 2>&1

    echo "Available processors"

    nproc

    LC_ALL=C lscpu |
        grep -E \
        'Model name|^CPU\(s\):|Thread\(s\) per core|Core\(s\) per socket|Socket\(s\)'

    free -h

} > "$environment"

java \
    -Xms256m \
    -Xmx512m \
    ConcurrencyLab.java |
    tee "$output"

python3 analyze.py "$output"

echo
echo "Benchmark completed"
echo "$output"
echo "$environment"