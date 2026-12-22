#!/usr/bin/env python3

import csv
import statistics
import sys

from collections import defaultdict
from pathlib import Path

def load_results(path):
    groups = defaultdict(list)

    with path.open(encoding="utf-8",newline="") as file:
        reader = csv.DictReader(file)
        for row in reader:
            groups[row["mode"]].append({
                "round": int(row["round"]),
                "ms": float(row["ms"]),
                "tasks_s": float(row["tasks_s"]),
                "p95_ms": float(row["p95_ms"]),
                "p99_ms": float(row["p99_ms"])
            })

    return groups


def median(rows, field):
    return statistics.median(row[field] for row in rows)


def summarize(groups):
    if "cpu-direct" not in groups:
        raise ValueError("Missing sequential baseline")

    baseline = median(groups["cpu-direct"],"ms")
    summaries = []

    order = [
        "cpu-direct",
        "cpu-1",
        "cpu-2",
        "cpu-4",
        "cpu-8",
        "cpu-16",
        "io-platform",
        "io-virtual"
    ]

    for mode in order:
        if mode not in groups:
            continue

        rows = groups[mode]

        if sorted(row["round"] for row in rows) != [1, 2, 3, 4, 5]:
            raise ValueError(f"Invalid repetitions for {mode}")

        elapsed = median(rows, "ms")
        throughput = median(rows, "tasks_s")

        p95 = median(rows, "p95_ms")
        p99 = median(rows, "p99_ms")

        deviation = statistics.stdev(row["ms"] for row in rows)

        speedup = None
        efficiency = None

        if mode.startswith("cpu-"):
            if mode == "cpu-direct":
                workers = 1
            else:
                workers = int(mode.split("-")[1])

            speedup = baseline / elapsed
            efficiency = (speedup / workers) * 100

        summaries.append({
            "mode": mode,
            "runs": len(rows),
            "median_ms": round(elapsed, 3),
            "stdev_ms": round(deviation, 3),
            "tasks_s": round(throughput, 2),
            "p95_ms": round(p95, 3),
            "p99_ms": round(p99, 3),
            "speedup": (
                round(speedup, 3)
                if speedup is not None
                else ""
            ),
            "efficiency_pct": (
                round(efficiency, 2)
                if efficiency is not None
                else ""
            )
        })

    return summaries


def print_results(summaries):
    print()

    print(
        f"{'Mode':<16}"
        f"{'Time ms':>12}"
        f"{'Tasks/s':>14}"
        f"{'P95 ms':>12}"
        f"{'P99 ms':>12}"
        f"{'Speedup':>12}"
        f"{'Eff. %':>12}"
    )

    print("-" * 90)

    for row in summaries:
        print(
            f"{row['mode']:<16}"
            f"{row['median_ms']:>12}"
            f"{row['tasks_s']:>14}"
            f"{row['p95_ms']:>12}"
            f"{row['p99_ms']:>12}"
            f"{row['speedup']:>12}"
            f"{row['efficiency_pct']:>12}"
        )

    cpu_results = [
        row for row in summaries
        if row["mode"].startswith("cpu-")
    ]

    fastest = min(
        cpu_results,
        key=lambda row: row["median_ms"]
    )

    print()
    print("Fastest observed CPU configuration:",fastest["mode"])
    print(
        "Median execution time:",
        fastest["median_ms"],
        "ms"
    )


def save_results(path, summaries):
    destination = path.with_name(
        path.stem + "-summary.csv"
    )

    with destination.open("w",newline="",encoding="utf-8") as file:
        writer = csv.DictWriter(
            file,
            fieldnames=summaries[0].keys()
        )

        writer.writeheader()
        writer.writerows(summaries)

    print("Summary:", destination)


def main():
    if len(sys.argv) != 2:
        raise SystemExit("Usage: python3 analyze.py benchmark.csv")

    path = Path(sys.argv[1])
    groups = load_results(path)
    summaries = summarize(groups)
    print_results(summaries)
    save_results(path, summaries)

if __name__ == "__main__":
    main()