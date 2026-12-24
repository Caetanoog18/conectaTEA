#!/usr/bin/env python3
"""Linux only. Run from the repository root after merging the PDF benchmark."""
import argparse
import csv
import json
import math
import os
import platform
import statistics
import subprocess
import time
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BASE = ROOT / "performance/reports/results/cpu-matrix"
LEVELS = (1, 2, 4)


def output(*args):
    return subprocess.check_output(args, text=True, stderr=subprocess.STDOUT).strip()


def cores():
    selected = {}
    for cpu in sorted(os.sched_getaffinity(0)):
        top = Path(f"/sys/devices/system/cpu/cpu{cpu}/topology")
        if not (top / "physical_package_id").is_file():
            raise SystemExit("Topologia indisponível em /sys. Execute no Fedora anfitrião.")
        key = tuple((top / name).read_text().strip()
                    for name in ("physical_package_id", "core_id"))
        selected.setdefault(key, cpu)
    if len(selected) < 4:
        raise SystemExit("São necessários quatro núcleos físicos disponíveis.")
    return list(selected.values())[:4]


def read_run(path, size, observations, rounds):
    with path.open(newline="") as src:
        rows = list(csv.DictReader(src))
    expected = {(r, w) for r in range(1, rounds + 1) for w in LEVELS}
    if len(rows) != len(expected) or {
        (int(row["round"]), int(row["workers"])) for row in rows
    } != expected:
        raise ValueError(f"Rodadas ausentes ou duplicadas em {path}")
    for row in rows:
        if (int(row["reports"]), int(row["observations"])) != (size, observations):
            raise ValueError(f"Carga incompatível em {path}")
        if int(row["pdf_bytes"]) <= 0:
            raise ValueError(f"PDF inválido em {path}")
        for key in ("duration_ms", "reports_per_second", "p95_render_ms", "cpu_cores"):
            x = float(row[key])
            if not math.isfinite(x) or x <= 0:
                raise ValueError(f"Métrica inválida em {path}: {key}")
    return rows


def summarize(folder, runs):
    result = []
    for n in LEVELS:
        baseline = None
        for w in LEVELS:
            def medians(key):
                return [statistics.median(float(row[key]) for row in run
                                          if int(row["workers"]) == w)
                        for run in runs[n]]
            times = medians("duration_ms")
            duration = statistics.median(times)
            if w == 1:
                baseline = duration
            result.append(dict(
                cores=n, workers=w, jvms=len(times),
                ms=round(duration, 3), min_ms=round(min(times), 3),
                max_ms=round(max(times), 3),
                pdf_s=round(statistics.median(medians("reports_per_second")), 3),
                p95_ms=round(statistics.median(medians("p95_render_ms")), 3),
                cpu_cores=round(statistics.median(medians("cpu_cores")), 3),
                speedup=round(baseline / duration, 4),
                reduction_pct=round(100 * (1 - duration / baseline), 2)))
    with (folder / "summary.csv").open("x", newline="") as dst:
        writer = csv.DictWriter(dst, fieldnames=list(result[0]))
        writer.writeheader()
        writer.writerows(result)
    for n in LEVELS:
        best = min((r for r in result if r["cores"] == n), key=lambda r: r["ms"])
        print(f"{n} núcleo(s): menor mediana com {best['workers']} trabalhador(es), "
              f"{best['ms']} ms, {best['pdf_s']} PDF/s")
    print(folder / "summary.csv")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("mode", choices=["smoke", "standard", "heavy"])
    args = parser.parse_args()
    os.chdir(ROOT)
    smoke = args.mode == "smoke"
    size, observations, rounds, warmups = (
        (6, 3, 3, 1) if smoke else (60, 20 if args.mode == "heavy" else 10, 9, 2))
    if not Path("mvnw").exists():
        raise SystemExit("Instale o script em performance/reports/.")
    if not smoke and output("git", "status", "--porcelain"):
        raise SystemExit("Faça o commit das alterações antes da medição definitiva.")
    cpus = cores()
    stamp = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%S%fZ")
    folder = BASE / f"{args.mode}-{stamp}"
    folder.mkdir(parents=True, exist_ok=False)
    revision = output("git", "rev-parse", "HEAD")
    sequence = [1, 2, 4] if smoke else [1, 2, 4, 2, 4, 1, 4, 1, 2]
    info = dict(revision=revision, mode=args.mode, cpus=cpus, sequence=sequence,
                system=platform.platform(), maven=output("./mvnw", "-version"),
                topology=output("lscpu", "-e=CPU,CORE,SOCKET"), rounds=rounds,
                warmups=warmups, reports=size, observations=observations)
    (folder / "environment.json").write_text(json.dumps(info, indent=2))
    runs = {n: [] for n in LEVELS}
    print(folder, flush=True)
    for index, n in enumerate(sequence, 1):
        if index > 1 and not smoke:
            time.sleep(60)
        if output("git", "rev-parse", "HEAD") != revision or (
                not smoke and output("git", "status", "--porcelain")):
            raise SystemExit("Revisão ou arquivos alterados durante o experimento.")
        mask = ",".join(map(str, cpus[:n]))
        prefix = folder / f"run-{index:02d}-cpu-{n}"
        path = prefix.with_suffix(".csv")
        command = ["taskset", "-c", mask, "./mvnw", "-B", "-ntp",
                   "-Dtest=PdfPerformanceBenchmarkTest", "-Dpdf.benchmark=true",
                   f"-Dpdf.batch={size}", f"-Dpdf.observations={observations}",
                   f"-Dpdf.rounds={rounds}", f"-Dpdf.warmups={warmups}",
                   f"-Dpdf.output={path}", "-DargLine=-Xms512m -Xmx2g", "test"]
        log = prefix.with_suffix(".log")
        print(f"[{index}/{len(sequence)}] CPUs {mask} | {log.name}", flush=True)
        with log.open("x") as stream:
            print(json.dumps(command), file=stream, flush=True)
            rc = subprocess.run(command, stdout=stream, stderr=subprocess.STDOUT)
        if rc.returncode or not path.exists():
            raise SystemExit(f"Falha na execução. Consulte {log}")
        runs[n].append(read_run(path, size, observations, rounds))
    summarize(folder, runs)


if __name__ == "__main__":
    main()
