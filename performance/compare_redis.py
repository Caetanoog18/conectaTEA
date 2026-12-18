from pathlib import Path
from statistics import median
import re

RESULTS = Path(__file__).resolve().parent / "results"

METRICS = ("avg", "med", "p(95)", "p(99)", "max")


def find_batch(label: str, page: int) -> list[Path]:
    pattern = f"*-{label}-page-{page}-round-1.txt"
    candidates = sorted(RESULTS.glob(pattern), reverse=True)

    for candidate in candidates:
        prefix = candidate.name.removesuffix("-round-1.txt")

        files = [
            RESULTS / f"{prefix}-round-{number}.txt"
            for number in range(1, 4)
        ]

        if all(file.is_file() for file in files):
            return files

    raise FileNotFoundError(
        f"No complete benchmark for {label}, page {page}"
    )


def read_duration(line: str, metric: str) -> float:
    pattern = rf"{re.escape(metric)}=\s*([\d.]+)(ms|µs|us|s)\b"
    match = re.search(pattern, line)

    if match is None:
        raise ValueError(f"Missing metric: {metric}")

    value = float(match.group(1))
    unit = match.group(2)

    factors = {
        "ms": 1,
        "µs": 0.001,
        "us": 0.001,
        "s": 1000,
    }

    return value * factors[unit]


def read_round(file: Path) -> dict[str, float]:
    content = file.read_text(encoding="utf-8")

    duration = next(
        line for line in content.splitlines()
        if "student_list_duration" in line and "avg=" in line
    )

    failures = re.search(
        r"student_list_failures\.+:\s*[\d.]+%\s+(\d+) out of (\d+)",
        content,
    )

    if failures is None:
        raise ValueError(f"Missing failure count: {file.name}")

    if int(failures.group(1)) != 0:
        raise ValueError(f"Failed requests: {file.name}")

    if int(failures.group(2)) == 0:
        raise ValueError(f"Empty benchmark: {file.name}")

    return {
        metric: read_duration(duration, metric)
        for metric in METRICS
    }


def summarize(files: list[Path]) -> dict[str, float]:
    rounds = [read_round(file) for file in files]

    return {
        metric: median(result[metric] for result in rounds)
        for metric in METRICS
    }


def compare(page: int) -> None:
    disabled_files = find_batch("redis-off", page)
    enabled_files = find_batch("redis-on", page)

    disabled = summarize(disabled_files)
    enabled = summarize(enabled_files)

    print()
    print(f"Page: {page}")
    print(f"Disabled: {disabled_files[0].name}")
    print(f"Enabled: {enabled_files[0].name}")
    print()

    print(
        f"{'Metric':<12}"
        f"{'Redis off':>15}"
        f"{'Redis on':>15}"
        f"{'Improvement':>16}"
    )

    print("-" * 58)

    for metric in METRICS:
        before = disabled[metric]
        after = enabled[metric]

        if before == 0:
            raise ValueError(f"Zero baseline for {metric}")

        improvement = (before - after) / before * 100

        print(
            f"{metric:<12}"
            f"{before:>15.3f}"
            f"{after:>15.3f}"
            f"{improvement:>15.2f}%"
        )


def main() -> None:
    for page in (0, 400):
        compare(page)

if __name__ == "__main__":
    main()