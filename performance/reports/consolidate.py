#!/usr/bin/env python3

import csv
import statistics

from pathlib import Path


RESULTS = Path(__file__).resolve().parent / "results"

output = []

for mode in ("standard", "heavy"):

    files = sorted(
        RESULTS.glob(f"pdf-{mode}-*-summary.csv")
    )

    if len(files) < 3:
        raise SystemExit(
            f"{mode}: expected at least three complete runs"
        )

    files = files[-3:]

    groups = {1: [], 2: [], 4: []}

    print()
    print("Experimento:", mode)

    for file in files:

        print("Fonte:", file.name)

        with file.open(encoding="utf-8") as source:
            rows = list(csv.DictReader(source))

        if len(rows) != 3:
            raise ValueError(f"Invalid summary: {file}")

        if {int(row["workers"]) for row in rows} != {1, 2, 4}:
            raise ValueError(f"Invalid workers: {file}")

        for row in rows:

            workers = int(row["workers"])

            if int(row["rounds"]) != 9:
                raise ValueError("Invalid number of rounds")

            expected_observations = 10 if mode == "standard" else 20

            if (
                int(row["reports"]) != 60
                or int(row["observations"]) != expected_observations
            ):
                raise ValueError("Inconsistent workload")

            groups[workers].append(row)

    baseline = statistics.median(
        float(row["median_duration_ms"])
        for row in groups[1]
    )

    for workers, rows in groups.items():

        def metric(field):
            return statistics.median(
                float(row[field]) for row in rows
            )

        duration = metric("median_duration_ms")
        speedup = baseline / duration

        result = {
            "mode": mode,
            "workers": workers,
            "independent_runs": len(rows),
            "duration_ms": round(duration, 3),
            "reports_per_second": round(
                metric("median_reports_per_second"), 3
            ),
            "p95_render_ms": round(
                metric("median_p95_render_ms"), 3
            ),
            "cpu_seconds": round(
                metric("median_cpu_seconds"), 3
            ),
            "cpu_cores": round(
                metric("median_cpu_cores"), 3
            ),
            "heap_after_mib": round(
                metric("median_heap_after_mib"), 3
            ),
            "speedup": round(speedup, 4),
            "efficiency_percent": round(
                100 * speedup / workers, 3
            ),
            "time_reduction_percent": round(
                100 * (baseline - duration) / baseline, 3
            )
        }

        output.append(result)

        print()
        for key, value in result.items():
            print(f"{key}: {value}")

destination = RESULTS / "consolidated.csv"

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

print()
print("Resultado consolidado:", destination)
