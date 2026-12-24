# CPU-Constrained Parallel PDF Rendering

## Objective

Evaluate the impact of available CPU resources on
parallel PDF rendering performance.

The experiment extends the existing PDF rendering
benchmark with controlled processor affinity.

## Experimental environment

The benchmark runs on Linux using taskset.

The controller identifies distinct physical cores
through the Linux CPU topology exposed in sysfs.

One logical processor is selected per physical core.

## CPU configurations

| Configuration | Available physical cores |
| --- | ---: |
| CPU1 | 1 |
| CPU2 | 2 |
| CPU4 | 4 |

## Rendering configurations

| Configuration | Workers |
| --- | ---: |
| Sequential | 1 |
| Parallel 2 | 2 |
| Parallel 4 | 4 |

## Workloads

| Workload | Reports | Observations |
| --- | ---: | ---: |
| Standard | 60 | 10 |
| Heavy | 60 | 20 |

All reports use deterministic synthetic data.

## Experimental protocol

Each workload is evaluated using:

- Three CPU configurations
- Three rendering worker configurations
- Three independent JVM executions per CPU configuration
- Two warm-up batches per worker configuration
- Nine measured rounds per worker configuration
- Rotating CPU execution order
- Rotating worker execution order
- A 60-second interval between consecutive JVM runs

The initial heap is configured at 512 MiB.

The maximum heap is configured at 2 GiB.

## Measurements

- Batch duration
- Reports per second
- Individual rendering P95
- JVM process CPU consumption
- Average equivalent CPU cores
- Heap usage
- Garbage collection activity
- Generated PDF size
- Parallel speedup
- Batch processing time reduction

## Statistical methodology

The median is computed for each independent JVM run.

The final reported value is the median of the three
independent run medians.

Minimum and maximum run medians are retained to
support variability analysis.

Speedup is calculated relative to the sequential
configuration under the same CPU affinity.

## Execution

Preliminary verification:

    python3 performance/reports/cpu_matrix.py smoke

Standard workload:

    python3 performance/reports/cpu_matrix.py standard

Heavy workload:

    python3 performance/reports/cpu_matrix.py heavy

## Reproducibility

Each execution records its Git revision, Maven environment,
processor topology, selected CPU identifiers and workload.

Results are stored in separate timestamped directories.

The controller rejects incomplete and duplicate rounds.

## Limitations

CPU affinity does not provide exclusive physical cores.

Operating system scheduling, background applications,
thermal conditions and dynamic CPU frequency may affect
the observed performance.

Processor affinity and container CPU quotas have different
scheduling characteristics.

The experiment isolates PDF rendering and excludes database
queries, authentication, network communication and HTTP
response transmission.

The JVM process CPU measurements also include runtime and
garbage collection activity.

Heap observations do not represent peak memory usage.

## Privacy

Only synthetic reports are generated.

Experimental results and logs remain excluded from
version control.

No production configuration or endpoint is modified.
