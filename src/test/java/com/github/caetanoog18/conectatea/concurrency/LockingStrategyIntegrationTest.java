package com.github.caetanoog18.conectatea.concurrency;

import com.github.caetanoog18.conectatea.TestcontainersConfiguration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.security.jwt.secret=" +
                "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=",
        "app.bootstrap.admin.cpf="
})
class LockingStrategyIntegrationTest {
    @Autowired
    private JdbcTemplate database;
    @Autowired
    private PlatformTransactionManager transactionManager;
    private TransactionTemplate transaction;
    private String table;

    @BeforeEach
    void setUp() {
        transaction = new TransactionTemplate(transactionManager);
        transaction.setTimeout(20);

        table = "concurrency_lab_" +
                UUID.randomUUID()
                        .toString()
                        .replace("-", "");

        database.execute(
                "CREATE TABLE " + table + """
                         (
                            id INTEGER PRIMARY KEY,
                            counter INTEGER NOT NULL,
                            version BIGINT NOT NULL
                         )
                        """
        );

        database.update(
                "INSERT INTO " + table +
                        " (id, counter, version) VALUES (1, 0, 0)"
        );
    }

    @AfterEach
    void cleanUp() {
        if (table != null) {
            database.execute(
                    "DROP TABLE IF EXISTS " + table
            );
        }
    }

    @Test
    void shouldDemonstrateLostUpdateWithoutProtection() throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(2);

        runTwice(() -> transaction.execute(status -> {
            int previous = readCounter();
            await(barrier);
            return database.update(
                    "UPDATE " + table +
                            " SET counter = ? WHERE id = 1",
                    previous + 1
            );
        }));

        assertThat(readCounter()).isEqualTo(1);
    }

    @Test
    void shouldDetectConflictUsingOptimisticLocking() throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(2);

        int successful = runTwice(() ->
                transaction.execute(status -> {

                    Long version = database.queryForObject(
                            "SELECT version FROM " + table +
                                    " WHERE id = 1",
                            Long.class
                    );

                    await(barrier);

                    return database.update(
                            "UPDATE " + table +
                                    " SET counter = counter + 1," +
                                    " version = version + 1" +
                                    " WHERE id = 1 AND version = ?",
                            version
                    );
                })
        );

        assertThat(successful).isEqualTo(1);
        assertThat(readCounter()).isEqualTo(1);
    }

    @Test
    void shouldSerializeUpdatesUsingPessimisticLocking() throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(2);

        int successful = runTwice(() -> {

            barrier.await(10, TimeUnit.SECONDS);

            return transaction.execute(status -> {

                Integer previous = database.queryForObject(
                        "SELECT counter FROM " + table +
                                " WHERE id = 1 FOR UPDATE",
                        Integer.class
                );

                return database.update(
                        "UPDATE " + table +
                                " SET counter = ? WHERE id = 1",
                        previous + 1
                );
            });
        });

        assertThat(successful).isEqualTo(2);
        assertThat(readCounter()).isEqualTo(2);
    }

    @Test
    void shouldPreserveBothAtomicUpdates() throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(2);

        int successful = runTwice(() -> {

            barrier.await(10, TimeUnit.SECONDS);

            return transaction.execute(status ->
                    database.update(
                            "UPDATE " + table +
                                    " SET counter = counter + 1" +
                                    " WHERE id = 1"
                    )
            );
        });

        assertThat(successful).isEqualTo(2);
        assertThat(readCounter()).isEqualTo(2);
    }

    private int readCounter() {
        return database.queryForObject(
                "SELECT counter FROM " + table +
                        " WHERE id = 1",
                Integer.class
        );
    }

    private void await(CyclicBarrier barrier) {
        try {
            barrier.await(10, TimeUnit.SECONDS);

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(exception);

        } catch (Exception exception) {

            throw new IllegalStateException(exception);
        }
    }

    private int runTwice(Callable<Integer> operation) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> first = executor.submit(operation);
            Future<Integer> second = executor.submit(operation);

            return first.get(30, TimeUnit.SECONDS) + second.get(30, TimeUnit.SECONDS);

        } finally {
            executor.shutdownNow();

            if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Executor did not terminate");
            }
        }
    }
}