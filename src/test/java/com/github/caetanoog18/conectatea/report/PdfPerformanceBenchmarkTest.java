package com.github.caetanoog18.conectatea.report;

import com.github.caetanoog18.conectatea.report.api.dto.StudentReportResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfSystemProperty(
        named = "pdf.benchmark",
        matches = "true"
)
class PdfPerformanceBenchmarkTest {
    private static final int[] WORKERS = {1, 2, 4};
    private final com.sun.management.OperatingSystemMXBean os =
            (com.sun.management.OperatingSystemMXBean)
                    ManagementFactory.getOperatingSystemMXBean();

    @Test
    void benchmark() throws Exception {
        int size = Integer.getInteger("pdf.batch", 60);
        int observations = Integer.getInteger("pdf.observations", 10);
        int rounds = Integer.getInteger("pdf.rounds", 9);
        int warmups = Integer.getInteger("pdf.warmups", 2);

        if (size < 1 || size > 500 ||
                observations < 1 || observations > 100 ||
                rounds < 1 || rounds > 50 ||
                warmups < 0 || warmups > 10) {
            throw new IllegalArgumentException("Invalid benchmark parameters");
        }

        Path output = Path.of(
                System.getProperty(
                        "pdf.output",
                        "performance/reports/results/benchmark.csv"
                )
        );

        Files.createDirectories(output.toAbsolutePath().getParent());

        Files.writeString(
                output,
                "round,position,workers,reports,observations,"
                        + "duration_ms,reports_per_second,"
                        + "mean_render_ms,p95_render_ms,"
                        + "cpu_seconds,cpu_cores,"
                        + "heap_before_mib,heap_after_mib,"
                        + "gc_count,gc_time_ms,pdf_bytes\n",
                StandardOpenOption.CREATE_NEW
        );

        var reports = SyntheticReportFactory.batch(size, observations);

        try (
                var sequential = new ParallelReportExecutor(1);
                var parallel2 = new ParallelReportExecutor(2);
                var parallel4 = new ParallelReportExecutor(4)
        ) {
            var executors = List.of(
                    sequential,
                    parallel2,
                    parallel4
            );

            for (int warmup = 0; warmup < warmups; warmup++) {
                for (var executor : executors) {
                    validate(executor.render(reports), reports);
                }
            }

            for (int round = 0; round < rounds; round++) {
                for (int position = 0; position < WORKERS.length; position++) {
                    int index = (round + position) % WORKERS.length;

                    measure(
                            round + 1,
                            position + 1,
                            WORKERS[index],
                            executors.get(index),
                            reports,
                            observations,
                            output
                    );
                }
            }
        }

        System.out.println("Results: " + output.toAbsolutePath());
    }

    private void measure(
            int round,
            int position,
            int workers,
            ParallelReportExecutor executor,
            List<StudentReportResponse> reports,
            int observations,
            Path output
    ) throws Exception {

        long heapBefore = heap();
        long gcBefore = gcCount();
        long gcTimeBefore = gcTime();

        long cpuStart = os.getProcessCpuTime();
        long start = System.nanoTime();

        var results = executor.render(reports);

        long elapsed = System.nanoTime() - start;
        long cpuEnd = os.getProcessCpuTime();

        long heapAfter = heap();
        long gcDelta = gcCount() - gcBefore;
        long gcTimeDelta = gcTime() - gcTimeBefore;

        validate(results, reports);

        double[] durations = results.stream()
                .mapToDouble(result ->
                        result.renderingNanos() / 1_000_000.0
                )
                .sorted()
                .toArray();

        double mean = java.util.Arrays.stream(durations)
                .average()
                .orElseThrow();

        double p95 = durations[
                (int) Math.ceil(durations.length * 0.95) - 1
        ];

        long bytes = results.stream()
                .mapToLong(result -> result.pdf().length)
                .sum();

        double seconds = elapsed / 1_000_000_000.0;

        double cpuSeconds = cpuStart >= 0 && cpuEnd >= cpuStart
                ? (cpuEnd - cpuStart) / 1_000_000_000.0
                : Double.NaN;

        double cpuCores = cpuSeconds / seconds;

        String row = String.format(
                Locale.ROOT,
                "%d,%d,%d,%d,%d,%.3f,%.6f,%.3f,%.3f,"
                        + "%.6f,%.6f,%.3f,%.3f,%d,%d,%d%n",
                round,
                position,
                workers,
                reports.size(),
                observations,
                elapsed / 1_000_000.0,
                reports.size() / seconds,
                mean,
                p95,
                cpuSeconds,
                cpuCores,
                heapBefore / 1048576.0,
                heapAfter / 1048576.0,
                gcDelta,
                gcTimeDelta,
                bytes
        );

        Files.writeString(
                output,
                row,
                StandardOpenOption.APPEND
        );

        System.out.printf(
                Locale.ROOT,
                "Round %d | Workers %d | %.3f ms | %.3f PDFs/s%n",
                round,
                workers,
                elapsed / 1_000_000.0,
                reports.size() / seconds
        );
    }

    private void validate(
            List<ParallelReportExecutor.RenderedReport> results,
            List<StudentReportResponse> reports
    ) {
        assertThat(results).hasSize(reports.size());

        for (int index = 0; index < results.size(); index++) {
            var result = results.get(index);

            assertThat(result.reportId()).isEqualTo(reports.get(index).reportId());
            assertThat(result.pdf()).isNotEmpty();
            assertThat(result.pdf().length).isGreaterThan(4);

            assertThat(new String(
                    result.pdf(),
                    0,
                    4,
                    java.nio.charset.StandardCharsets.US_ASCII
            )).isEqualTo("%PDF");
        }
    }

    private long heap() {
        return ManagementFactory.getMemoryMXBean()
                .getHeapMemoryUsage()
                .getUsed();
    }

    private long gcCount() {
        return ManagementFactory.getGarbageCollectorMXBeans()
                .stream()
                .mapToLong(bean ->
                        Math.max(0, bean.getCollectionCount())
                )
                .sum();
    }

    private long gcTime() {
        return ManagementFactory.getGarbageCollectorMXBeans()
                .stream()
                .mapToLong(bean ->
                        Math.max(0, bean.getCollectionTime())
                )
                .sum();
    }
}
