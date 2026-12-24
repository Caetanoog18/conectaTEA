# Parallel PDF Report Evaluation

## Objective

Evaluate the performance and correctness of sequential and
parallel PDF rendering using the existing ConectaTEA renderer.

## Scope

The experiment operates exclusively on synthetic report DTOs.

No production endpoint, database migration, authorization rule
or application delivery workflow is modified.

## Configurations

| Configuration | Workers |
| --- | ---: |
| Sequential | 1 |
| Parallel | 2 |
| Parallel | 4 |

Parallel execution uses a fixed-size thread pool and a bounded
queue. Submission occurs in bounded windows.

Every rendering operation creates an independent PDF document.

## Workloads

| Workload | Reports | Observations | Warmups | Rounds |
| --- | ---: | ---: | ---: | ---: |
| Smoke | 6 | 3 | 1 | 3 |
| Standard | 60 | 10 | 2 | 9 |
| Heavy | 60 | 20 | 2 | 9 |

The configuration order rotates between measured rounds.

## Metrics

- Batch duration
- Reports per second
- Individual rendering time
- Individual rendering P95
- JVM process CPU time
- Average equivalent CPU cores
- Heap usage before and after processing
- Garbage collection count and elapsed time
- Generated PDF size
- Speedup
- Parallel efficiency

## Correctness

Automated tests verify:

- Report ordering
- Unique identifiers
- Textual equivalence
- Isolation of synthetic report contents
- Error propagation
- Executor reuse
- Invalid configuration rejection

## Execution

Run functional tests:

    ./mvnw -Dtest=StudentReportPdfRendererTest,ParallelReportExecutorTest test

Run benchmarks:

    bash performance/reports/benchmark.sh smoke
    bash performance/reports/benchmark.sh standard
    bash performance/reports/benchmark.sh heavy

Analyze measurements:

    python3 performance/reports/analyze.py standard
    python3 performance/reports/analyze.py heavy

## Statistical analysis

Batch durations are summarized using the median and quartiles.

Speedup is calculated as T1 / Tp.

Parallel efficiency is calculated as speedup / workers.

The reported rendering P95 is the median of the individual
per-round percentiles.

## Limitations

This benchmark isolates PDF rendering.

Database access, network latency, authorization, user sessions,
HTTP processing and file downloads are excluded.

Heap measurements are instantaneous observations and do not
represent peak memory usage.

CPU measurements cover the entire JVM process, including
garbage collection and runtime activity.

The benchmark retains the generated batch in memory.

Measurements are performed in a shared JVM. Repeated runs in
independent JVM processes are recommended for stronger evidence.

Production adoption requires separate resource management,
authorization, tenant isolation and operational validation.

## Privacy

Only deterministic synthetic data is used.

Raw experimental results remain excluded from version control.
