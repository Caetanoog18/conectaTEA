package com.github.caetanoog18.conectatea.concurrency;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExecutorSafetyTest {
    private record TaskContext(UUID institutionId, UUID userId) {
    }

    @Test
    void shouldRejectTasksWhenQueueIsFull() throws Exception {
        CountDownLatch release = new CountDownLatch(1);

        try (ThreadPoolExecutor executor =
                     new ThreadPoolExecutor(
                             1,
                             1,
                             0,
                             TimeUnit.SECONDS,
                             new ArrayBlockingQueue<>(1),
                             new ThreadPoolExecutor.AbortPolicy()
                     )) {

            var running = executor.submit(
                    () -> release.await(
                            10,
                            TimeUnit.SECONDS
                    )
            );

            try {

                var queued = executor.submit(() -> 2);

                assertThatThrownBy(() -> executor.submit(() -> 3))
                        .isInstanceOf(RejectedExecutionException.class);

                assertThat(queued.cancel(false)).isTrue();
                assertThat(queued.isCancelled()).isTrue();

            } finally {

                release.countDown();
            }

            assertThat(running.get(15, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void shouldPreserveExplicitInstitutionContext() throws Exception {
        TaskContext first = new TaskContext(UUID.randomUUID(), UUID.randomUUID());
        TaskContext second = new TaskContext(UUID.randomUUID(), UUID.randomUUID());

        try (var executor = Executors.newSingleThreadExecutor()) {
            var firstResult = executor.submit(() -> first.institutionId());
            var secondResult = executor.submit(() -> second.institutionId());

            assertThat(firstResult.get(5, TimeUnit.SECONDS)).isEqualTo(first.institutionId());
            assertThat(secondResult.get(5, TimeUnit.SECONDS)).isEqualTo(second.institutionId());
            assertThat(first.institutionId()).isNotEqualTo(second.institutionId());
        }
    }

    @Test
    void shouldRemoveThreadLocalAfterTask() throws Exception {
        ThreadLocal<UUID> context = new ThreadLocal<>();
        UUID institutionId = UUID.randomUUID();

        try (var executor = Executors.newSingleThreadExecutor()) {
            var first = executor.submit(() -> {
                try {
                    context.set(institutionId);
                    return context.get();

                } finally {

                    context.remove();
                }
            });

            assertThat(first.get(5, TimeUnit.SECONDS)).isEqualTo(institutionId);
            var second = executor.submit(context::get);

            assertThat(second.get(5, TimeUnit.SECONDS)).isNull();
        }
    }

    @Test
    void shouldPropagateAsyncFailure() {
        try (var executor = Executors.newFixedThreadPool(2)) {
            CompletableFuture<Integer> result =
                    CompletableFuture.supplyAsync(() -> {
                        throw new IllegalStateException("Synthetic failure");
                    }, executor);

            assertThatThrownBy(result::join).hasCauseInstanceOf(IllegalStateException.class);
        }
    }

    @Test
    void shouldLimitVirtualThreadConcurrency() throws Exception {
        Semaphore permits = new Semaphore(4);
        AtomicInteger running = new AtomicInteger();
        AtomicInteger maximum = new AtomicInteger();
        CountDownLatch entered = new CountDownLatch(4);
        CountDownLatch release = new CountDownLatch(1);

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var futures = new java.util.ArrayList<java.util.concurrent.Future<Boolean>>();

            try {

                for (int i = 0; i < 32; i++) {
                    futures.add(executor.submit(() -> {
                        permits.acquire();
                        try {

                            int current = running.incrementAndGet();
                            maximum.accumulateAndGet(
                                    current,
                                    Math::max
                            );

                            entered.countDown();

                            return release.await(10, TimeUnit.SECONDS);

                        } finally {
                            running.decrementAndGet();
                            permits.release();
                        }
                    }));
                }

                assertThat(
                        entered.await(
                                5,
                                TimeUnit.SECONDS
                        )
                ).isTrue();

                assertThat(maximum.get()).isEqualTo(4);

            } finally {

                release.countDown();
            }

            for (var future : futures) {
                assertThat(future.get(15, TimeUnit.SECONDS)
                ).isTrue();
            }

            assertThat(maximum.get()).isEqualTo(4);
            assertThat(running.get()).isZero();
            assertThat(permits.availablePermits()).isEqualTo(4);
        }
    }

    @Test
    void shouldExecuteUsingVirtualThread() throws Exception {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var result = executor.submit(() -> Thread.currentThread().isVirtual());
            assertThat(result.get(5, TimeUnit.SECONDS)).isTrue();
        }
    }
}