import java.util.*;
import java.util.concurrent.*;

import static java.util.concurrent.TimeUnit.*;

public class ConcurrencyLab {
    static final int N = 64;
    static final Semaphore slots = new Semaphore(8);

    static long work(int id, boolean io) {
        if (io) {
            try {
                slots.acquire();
                try {
                    Thread.sleep(20);
                    return id;

                } finally {
                    slots.release();
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new CancellationException();
            }
        }

        long sum = 0;

        for (int n = 2 + id * 20000; n < 20002 + id * 20000; n++) {
            int d = 2;
            while (d * d <= n && n % d != 0) {
                d++;
            }

            if (d * d > n) {
                sum += n;
            }
        }

        return sum;
    }

    static ThreadPoolExecutor pool(int p, int queue) {
        return new ThreadPoolExecutor(
                p,
                p,
                0,
                SECONDS,
                new ArrayBlockingQueue<>(queue),
                new ThreadPoolExecutor.AbortPolicy()
        );
    }

    static void checkQueue() throws Exception {
        var gate = new CountDownLatch(1);

        try (var executor = pool(1, 1)) {
            var first = executor.submit(() -> gate.await(5, SECONDS));
            try {
                var second = executor.submit(() -> 2);
                try {
                    executor.submit(() -> 3);
                    throw new AssertionError("Missing rejection");

                } catch (RejectedExecutionException expected) {
                    if (!second.cancel(false)) {
                        throw new AssertionError();
                    }
                }

            } finally {
                gate.countDown();
            }

            if (!first.get(6, SECONDS)) {
                throw new AssertionError();
            }
        }
    }

    static void batch(String mode, Executor executor, int round, long[] ref) throws Exception {
        boolean io = mode.startsWith("io");
        var futures = new ArrayList<CompletableFuture<Long>>();
        long[] latency = new long[N];
        long start = System.nanoTime();

        for (int i = 0; i < N; i++) {
            int id = i;
            long sent = System.nanoTime();

            futures.add(
                    CompletableFuture.supplyAsync(() -> {
                        long value = work(id, io);
                        latency[id] = System.nanoTime() - sent;
                        return value;
                    }, executor)
            );
        }

        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).get(30, SECONDS);

        double ms = (System.nanoTime() - start) / 1e6;

        for (int i = 0; i < N; i++) {
            if (futures.get(i).join() != (io ? i : ref[i])) {
                throw new AssertionError(mode + "/" + i);
            }
        }

        Arrays.sort(latency);

        if (round > 0) {
            System.out.printf(
                    Locale.ROOT,
                    "%d,%s,%.3f,%.2f,%.3f,%.3f%n",
                    round,
                    mode,
                    ms,
                    N * 1000 / ms,
                    latency[60] / 1e6,
                    latency[63] / 1e6
            );
        }
    }

    public static void main(String[] args) throws Exception {
        checkQueue();

        long[] ref = new long[N];

        for (int i = 0; i < N; i++) {
            ref[i] = work(i, false);
        }

        var modes = new LinkedHashMap<String, Executor>();

        modes.put("cpu-direct", Runnable::run);

        for (int p : List.of(1, 2, 4, 8, 16)) {
            if (p <= Runtime.getRuntime().availableProcessors()) {
                modes.put("cpu-" + p, pool(p, N));
            }
        }

        modes.put("io-platform", pool(8, N));
        modes.put("io-virtual", Executors.newVirtualThreadPerTaskExecutor());

        var order = new ArrayList<>(modes.keySet());
        var random = new Random(19);

        System.out.println("round,mode,ms,tasks_s,p95_ms,p99_ms");

        try {
            for (int r = -1; r <= 5; r++) {
                Collections.shuffle(order, random);
                for (String mode : order) {
                    batch(mode, modes.get(mode), r, ref);
                }
            }

        } finally {
            for (Executor e : modes.values()) {
                if (e instanceof ExecutorService pool) {
                    pool.shutdownNow();
                }
            }
        }
    }
}