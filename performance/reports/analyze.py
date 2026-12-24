#!/usr/bin/env python3

import csv
import math
import statistics
import sys

from collections import defaultdict
from pathlib import Path


ROOT = Path(__file__).resolve().parent

RESULTS = ROOT / "results"


def median(rows, field):
    values = [
        float(row[field])
        for row in rows
        if math.isfinite(float(row[field]))
    ]

    return statistics.median(values) if values else math.nan


def analyze(path):

    with path.open(encoding="utf-8") as source:
        rows = list(csv.DictReader(source))

    if not rows:
        raise ValueError("Empty benchmark")

    groups = defaultdict(list)

    seen = set()

    workload = {
        (row["reports"], row["observations"])
        for row in rows
    }

    if len(workload) != 1:
        raise ValueError("Inconsistent workload")

    for row in rows:
        workers = int(row["workers"])
        number = int(row["round"])

        key = (number, workers)

        if key in seen:
            raise ValueError(f"Duplicate measurement: {key}")

        if float(row["duration_ms"]) <= 0:
            raise ValueError("Invalid duration")

        if int(row["pdf_bytes"]) <= 0:
            raise ValueError("No generated PDF data")

        seen.add(key)
        groups[workers].append(row)

    if set(groups) != {1, 2, 4}:
        raise ValueError("Expected 1, 2 and 4 workers")

    expected_rounds = 3 if "smoke" in path.name else 9

    expected = set(range(1, expected_rounds + 1))

    for workers, values in groups.items():
        rounds = {int(row["round"]) for row in values}

        if rounds != expected:
            raise ValueError(
                f"Incomplete rounds for {workers} workers"
            )

    baseline = median(groups[1], "duration_ms")

    output = []

    print()
    print("Arquivo:", path.name)
    print("Relatórios por lote:", rows[0]["reports"])
    print("Observações por relatório:", rows[0]["observations"])

    print()
    print(
        f"{'Threads':>8}"
        f"{'Tempo ms':>14}"
        f"{'PDF/s':>12}"
        f"{'P95 ms':>12}"
        f"{'Speedup':>12}"
        f"{'Efic. %':>12}"
        f"{'Redução %':>13}"
    )

    for workers in sorted(groups):

        values = groups[workers]

        duration = median(values, "duration_ms")

        throughput = median(
            values,
            "reports_per_second"
        )

        p95 = median(values, "p95_render_ms")

        speedup = baseline / duration

        efficiency = 100 * speedup / workers

        reduction = 100 * (baseline - duration) / baseline

        durations = [
            float(row["duration_ms"])
            for row in values
        ]

        q1, _, q3 = statistics.quantiles(
            durations,
            n=4,
            method="inclusive"
        )

        result = {
            "workers": workers,
            "rounds": len(values),
            "reports": int(values[0]["reports"]),
            "observations": int(values[0]["observations"]),
            "median_duration_ms": round(duration, 3),
            "duration_q1_ms": round(q1, 3),
            "duration_q3_ms": round(q3, 3),
            "median_reports_per_second": round(throughput, 3),
            "median_mean_render_ms": round(
                median(values, "mean_render_ms"), 3
            ),
            "median_p95_render_ms": round(p95, 3),
            "speedup": round(speedup, 4),
            "efficiency_percent": round(efficiency, 3),
            "time_reduction_percent": round(reduction, 3),
            "median_cpu_seconds": round(
                median(values, "cpu_seconds"), 3
            ),
            "median_cpu_cores": round(
                median(values, "cpu_cores"), 3
            ),
            "median_heap_before_mib": round(
                median(values, "heap_before_mib"), 3
            ),
            "median_heap_after_mib": round(
                median(values, "heap_after_mib"), 3
            ),
            "total_gc_count": sum(
                int(row["gc_count"]) for row in values
            ),
            "total_gc_time_ms": sum(
                int(row["gc_time_ms"]) for row in values
            )
        }

        output.append(result)

        print(
            f"{workers:>8}"
            f"{duration:>14.3f}"
            f"{throughput:>12.3f}"
            f"{p95:>12.3f}"
            f"{speedup:>12.3f}"
            f"{efficiency:>12.2f}"
            f"{reduction:>13.2f}"
        )

    destination = path.with_name(
        path.stem + "-summary.csv"
    )

    with destination.open(
        "w",
        encoding="utf-8",
        newline=""
    ) as target:

        writer = csv.DictWriter(
            target,
            fieldnames=output[0].keys()
        )

        writer.writeheader()
        writer.writerows(output)

    best = min(
        output,
        key=lambda item: item["median_duration_ms"]
    )

    print()
    print("Menor tempo mediano:", best["workers"], "thread(s)")
    print("Resumo:", destination)


def main():

    mode = sys.argv[1] if len(sys.argv) > 1 else "standard"

    if mode not in {"smoke", "standard", "heavy"}:
        raise SystemExit("Use smoke, standard or heavy")

    files = sorted(
        path
        for path in RESULTS.glob(f"pdf-{mode}-*.csv")
        if not path.name.endswith("-summary.csv")
    )

    if not files:
        raise SystemExit("No benchmark results found")

    analyze(files[-1])


if __name__ == "__main__":
    main()
