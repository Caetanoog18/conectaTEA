from pathlib import Path
from statistics import median
import re


RESULTS = Path(__file__).resolve().parent / "results"

DURATION_PATTERN = re.compile(
    r"(avg|med|p\(95\)|p\(99\)|max)="
    r"\s*([\d.]+)(µs|μs|us|ms|s)"
)

FAILURE_PATTERN = re.compile(
    r"student_list_failures\.*:\s*([\d.]+)%"
)

MULTIPLIERS = {
    "µs": 0.001,
    "μs": 0.001,
    "us": 0.001,
    "ms": 1.0,
    "s": 1000.0,
}

METRICS = [
    "avg",
    "med",
    "p(95)",
    "p(99)",
    "max",
]


def find_latest_batch(label: str, page: int) -> list[Path]:
    pattern = f"*-{label}-page-{page}-round-1.txt"

    candidates = sorted(RESULTS.glob(pattern), reverse=True)

    for candidate in candidates:
        prefix = candidate.name.removesuffix("-round-1.txt")

        files = [
            RESULTS / f"{prefix}-round-{number}.txt"
            for number in range(1, 4)
        ]

        if all(file.exists() for file in files):
            return files

    raise FileNotFoundError(
        f"Missing complete batch: {label}, page {page}"
    )


def read_metrics(file: Path) -> dict[str, float]:
    content = file.read_text(encoding="utf-8")

    failures = FAILURE_PATTERN.search(content)

    if failures is None:
        raise ValueError(f"Missing failure metric in {file.name}")

    if float(failures.group(1)) > 0:
        raise ValueError(f"Request failures detected in {file.name}")

    duration_line = next(
        (
            line
            for line in content.splitlines()
            if "student_list_duration" in line and "avg=" in line
        ),
        None,
    )

    if duration_line is None:
        raise ValueError(f"Missing duration metric in {file.name}")

    values = {
        name: float(value) * MULTIPLIERS[unit]
        for name, value, unit in DURATION_PATTERN.findall(duration_line)
    }

    if any(metric not in values for metric in METRICS):
        raise ValueError(f"Incomplete duration metrics in {file.name}")

    return values


def summarize(files: list[Path]) -> dict[str, float]:
    samples = [read_metrics(file) for file in files]

    return {
        metric: median(sample[metric] for sample in samples)
        for metric in METRICS
    }


def improvement(before: float, after: float) -> float:
    if before <= 0:
        raise ValueError("Invalid baseline duration")

    return (before - after) / before * 100


def compare(page: int) -> None:
    before_files = find_latest_batch("before", page)
    after_files = find_latest_batch("after", page)

    before = summarize(before_files)
    after = summarize(after_files)

    print()
    print(f"Page: {page}")
    print(f"Before: {before_files[0].name}")
    print(f"After:  {after_files[0].name}")
    print()
    print(
        f"{'Metric':<12}"
        f"{'Before (ms)':>15}"
        f"{'After (ms)':>15}"
        f"{'Improvement':>16}"
    )

    print("-" * 58)

    for metric in METRICS:
        change = improvement(before[metric], after[metric])

        print(
            f"{metric:<12}"
            f"{before[metric]:>15.3f}"
            f"{after[metric]:>15.3f}"
            f"{change:>15.2f}%"
        )


def main() -> None:
    for page in (0, 400):
        compare(page)

if __name__ == "__main__":
    main()