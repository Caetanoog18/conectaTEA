package com.github.caetanoog18.conectatea.report;

import com.github.caetanoog18.conectatea.report.api.dto.StudentReportResponse;
import com.github.caetanoog18.conectatea.report.infrastructure.StudentReportPdfRenderer;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

final class ParallelReportExecutor implements AutoCloseable {
    private final StudentReportPdfRenderer renderer;
    private final ThreadPoolExecutor executor;
    private final int workers;

    record RenderedReport(UUID reportId, byte[] pdf, long renderingNanos) {
    }

    ParallelReportExecutor(int workers) {
        this(workers, new StudentReportPdfRenderer());
    }

    ParallelReportExecutor(int workers, StudentReportPdfRenderer renderer) {
        if (workers < 1 || workers > 4) {
            throw new IllegalArgumentException("Workers must be between 1 and 4");
        }

        this.workers = workers;
        this.renderer = Objects.requireNonNull(renderer);

        if (workers == 1) {
            this.executor = null;
        } else {
            this.executor = new ThreadPoolExecutor(
                    workers,
                    workers,
                    0L,
                    TimeUnit.MILLISECONDS,
                    new ArrayBlockingQueue<>(workers * 2),
                    Thread.ofPlatform()
                            .name("pdf-benchmark-", 0)
                            .factory(),
                    new ThreadPoolExecutor.AbortPolicy()
            );

            this.executor.prestartAllCoreThreads();
        }
    }

    List<RenderedReport> render(List<StudentReportResponse> reports) throws InterruptedException, ExecutionException {
        Objects.requireNonNull(reports);

        if (workers == 1) {
            List<RenderedReport> results =
                    new ArrayList<>(reports.size());

            for (var report : reports) {
                results.add(renderOne(report));
            }

            return List.copyOf(results);
        }

        List<RenderedReport> results = new ArrayList<>(reports.size());

        int window = workers * 2;

        for (int start = 0;
             start < reports.size();
             start += window) {

            int end = Math.min(start + window, reports.size());

            List<Future<RenderedReport>> futures = new ArrayList<>(end - start);

            try {
                for (int index = start; index < end; index++) {
                    var report = reports.get(index);

                    futures.add(executor.submit(() -> renderOne(report)));
                }

                for (var future : futures) {
                    results.add(future.get());
                }
            } finally {
                for (var future : futures) {
                    if (!future.isDone()) {
                        future.cancel(true);
                    }
                }
            }
        }

        return List.copyOf(results);
    }

    private RenderedReport renderOne(StudentReportResponse report) {
        long start = System.nanoTime();

        byte[] pdf = renderer.render(report);

        long elapsed = System.nanoTime() - start;

        return new RenderedReport(
                report.reportId(),
                pdf,
                elapsed
        );
    }

    @Override
    public void close() {
        if (executor == null) {
            return;
        }

        executor.shutdown();

        try {
            if (!executor.awaitTermination(
                    30,
                    TimeUnit.SECONDS
            )) {
                executor.shutdownNow();
            }
        } catch (InterruptedException exception) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
