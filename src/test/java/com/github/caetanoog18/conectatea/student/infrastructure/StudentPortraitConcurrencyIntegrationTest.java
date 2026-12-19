package com.github.caetanoog18.conectatea.student.infrastructure;

import com.github.caetanoog18.conectatea.TestcontainersConfiguration;
import com.github.caetanoog18.conectatea.student.domain.Student;
import com.github.caetanoog18.conectatea.support.TestCpf;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.security.jwt.secret=" +
                "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=",
        "app.bootstrap.admin.cpf="
})
class StudentPortraitConcurrencyIntegrationTest {

    private static final int THREAD_COUNT = 8;

    private static final int WRITE_OPERATIONS = 32;

    private static final int DELETE_OPERATIONS = 16;

    private static final int TIMEOUT_SECONDS = 30;

    @Autowired
    private StudentPortraitRepository portraitRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactionTemplate;

    private UUID institutionId;

    @BeforeEach
    void setUp() {
        transactionTemplate = new TransactionTemplate(
                transactionManager
        );

        transactionTemplate.setTimeout(TIMEOUT_SECONDS);

        institutionId = UUID.randomUUID();

        jdbcTemplate.update(
                """
                INSERT INTO institutions (
                    id,
                    name,
                    email,
                    city,
                    state
                )
                VALUES (?, ?, ?, ?, ?)
                """,
                institutionId,
                "Concurrency School",
                institutionId + "@example.org",
                "Blumenau",
                "SC"
        );
    }

    @AfterEach
    void cleanUp() {
        if (institutionId == null) {
            return;
        }

        transactionTemplate.executeWithoutResult(status -> {
            jdbcTemplate.update(
                    """
                    DELETE FROM student_portraits
                    WHERE institution_id = ?
                    """,
                    institutionId
            );

            jdbcTemplate.update(
                    """
                    DELETE FROM students
                    WHERE institution_id = ?
                    """,
                    institutionId
            );

            jdbcTemplate.update(
                    """
                    DELETE FROM institutions
                    WHERE id = ?
                    """,
                    institutionId
            );
        });
    }

    @Test
    void shouldHandleConcurrentWritesToSameStudent()
            throws Exception {

        UUID studentId = createStudent();

        List<Boolean> results = executeConcurrently(
                WRITE_OPERATIONS,
                index -> portraitRepository.save(
                        institutionId,
                        studentId,
                        photo(index)
                )
        );

        assertThat(results)
                .hasSize(WRITE_OPERATIONS)
                .containsOnly(true);

        assertThat(countPortraits(studentId))
                .isEqualTo(1);

        byte[] storedPhoto = portraitRepository
                .findByInstitutionIdAndStudentId(
                        institutionId,
                        studentId
                )
                .orElseThrow();

        List<String> expectedValues = new ArrayList<>();

        for (int index = 0; index < WRITE_OPERATIONS; index++) {
            expectedValues.add("portrait-" + index);
        }

        String storedValue = new String(
                storedPhoto,
                StandardCharsets.UTF_8
        );

        assertThat(expectedValues).contains(storedValue);
    }

    @Test
    void shouldKeepDifferentStudentPortraitsIndependent()
            throws Exception {

        List<UUID> studentIds = new ArrayList<>();

        for (int index = 0; index < WRITE_OPERATIONS; index++) {
            studentIds.add(createStudent());
        }

        List<Boolean> results = executeConcurrently(
                WRITE_OPERATIONS,
                index -> portraitRepository.save(
                        institutionId,
                        studentIds.get(index),
                        photo(index)
                )
        );

        assertThat(results)
                .hasSize(WRITE_OPERATIONS)
                .containsOnly(true);

        for (int index = 0; index < WRITE_OPERATIONS; index++) {
            UUID studentId = studentIds.get(index);

            byte[] stored = portraitRepository
                    .findByInstitutionIdAndStudentId(
                            institutionId,
                            studentId
                    )
                    .orElseThrow();

            assertThat(stored)
                    .containsExactly(photo(index));

            assertThat(countPortraits(studentId))
                    .isEqualTo(1);
        }
    }

    @Test
    void shouldHandleConcurrentDeletesIdempotently()
            throws Exception {

        UUID studentId = createStudent();

        boolean saved = portraitRepository.save(
                institutionId,
                studentId,
                photo(0)
        );

        assertThat(saved).isTrue();

        List<Boolean> results = executeConcurrently(
                DELETE_OPERATIONS,
                index -> portraitRepository
                        .deleteByInstitutionIdAndStudentId(
                                institutionId,
                                studentId
                        )
        );

        long successfulDeletions = results.stream()
                .filter(Boolean.TRUE::equals)
                .count();

        assertThat(results).hasSize(DELETE_OPERATIONS);

        assertThat(successfulDeletions).isEqualTo(1);

        assertThat(countPortraits(studentId)).isZero();
    }

    private List<Boolean> executeConcurrently(
            int operationCount,
            IntFunction<Boolean> operation
    ) throws Exception {

        int workers = Math.min(
                THREAD_COUNT,
                operationCount
        );

        CountDownLatch ready = new CountDownLatch(workers);

        CountDownLatch start = new CountDownLatch(1);

        List<Future<Boolean>> futures = new ArrayList<>();

        ExecutorService executor =
                Executors.newFixedThreadPool(workers);

        try {
            for (int index = 0; index < operationCount; index++) {
                int operationIndex = index;

                futures.add(executor.submit(() -> {
                    ready.countDown();

                    boolean released = start.await(
                            TIMEOUT_SECONDS,
                            TimeUnit.SECONDS
                    );

                    if (!released) {
                        throw new IllegalStateException(
                                "Concurrent operation start timeout"
                        );
                    }

                    return transactionTemplate.execute(
                            status -> operation.apply(operationIndex)
                    );
                }));
            }

            boolean workersReady = ready.await(
                    TIMEOUT_SECONDS,
                    TimeUnit.SECONDS
            );

            assertThat(workersReady)
                    .as("All workers must be ready")
                    .isTrue();

            start.countDown();

            List<Boolean> results = new ArrayList<>();

            for (Future<Boolean> future : futures) {
                results.add(
                        future.get(
                                TIMEOUT_SECONDS,
                                TimeUnit.SECONDS
                        )
                );
            }

            return results;

        } finally {
            start.countDown();

            executor.shutdownNow();

            boolean terminated = executor.awaitTermination(
                    TIMEOUT_SECONDS,
                    TimeUnit.SECONDS
            );

            assertThat(terminated)
                    .as("Worker threads must terminate")
                    .isTrue();
        }
    }

    private UUID createStudent() {
        return Objects.requireNonNull(
                transactionTemplate.execute(status -> {
                    Student student = new Student(
                            "Estudante concorrência",
                            "Estudante",
                            LocalDate.of(2018, 7, 17),
                            "MAT-" + UUID.randomUUID(),
                            2026,
                            "2 ano",
                            "Turma A",
                            TestCpf.next()
                    );

                    student.assignInstitution(institutionId);

                    return studentRepository
                            .saveAndFlush(student)
                            .getId();
                })
        );
    }

    private byte[] photo(int index) {
        return ("portrait-" + index)
                .getBytes(StandardCharsets.UTF_8);
    }

    private long countPortraits(UUID studentId) {
        Long count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM student_portraits
                WHERE institution_id = ?
                  AND student_id = ?
                """,
                Long.class,
                institutionId,
                studentId
        );

        return count == null ? 0L : count;
    }
}