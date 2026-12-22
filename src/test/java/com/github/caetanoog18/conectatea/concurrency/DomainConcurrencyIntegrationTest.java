package com.github.caetanoog18.conectatea.concurrency;

import com.github.caetanoog18.conectatea.TestcontainersConfiguration;
import com.github.caetanoog18.conectatea.careteam.infrastructure.StudentProfessionalLinkRepository;
import com.github.caetanoog18.conectatea.identity.domain.User;
import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import com.github.caetanoog18.conectatea.identity.infrastructure.UserRepository;
import com.github.caetanoog18.conectatea.student.domain.Student;
import com.github.caetanoog18.conectatea.student.infrastructure.StudentRepository;
import com.github.caetanoog18.conectatea.support.CryptoFixtures;
import com.github.caetanoog18.conectatea.support.TestCpf;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CyclicBarrier;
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
class DomainConcurrencyIntegrationTest {
    private static final int WORKERS = 4;

    @Autowired
    private JdbcTemplate database;

    @Autowired
    private StudentRepository students;

    @Autowired
    private UserRepository users;

    @Autowired
    private StudentProfessionalLinkRepository links;

    @Autowired
    private CryptoFixtures fixtures;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private final ConcurrentLinkedQueue<UUID> createdUsers = new ConcurrentLinkedQueue<>();

    private TransactionTemplate transaction;
    private UUID firstSchool;
    private UUID secondSchool;

    @BeforeEach
    void setUp() {
        transaction = new TransactionTemplate(transactionManager);
        transaction.setTimeout(30);

        firstSchool = createSchool();
        secondSchool = createSchool();
    }

    @AfterEach
    void cleanUp() {
        transaction.executeWithoutResult(status -> {
            database.update("""
                    DELETE FROM student_professional_links
                    WHERE student_id IN (
                        SELECT id FROM students
                        WHERE institution_id IN (?, ?)
                    )
                    """, firstSchool, secondSchool);

            database.update("""
                    DELETE FROM students
                    WHERE institution_id IN (?, ?)
                    """, firstSchool, secondSchool);

            for (UUID userId : createdUsers) {
                database.update("DELETE FROM users WHERE id = ?", userId);
            }

            database.update("""
                    DELETE FROM institutions
                    WHERE id IN (?, ?)
                    """, firstSchool, secondSchool);
        });
    }

    @Test
    void shouldAllowOnlyOneUserWithSameCpf() throws Exception {
        String cpf = TestCpf.next();

        List<Boolean> results = race(WORKERS, index ->
                attemptUniqueInsert(() -> {
                    User user = new User(
                            "Concurrent User " + index,
                            UUID.randomUUID() + "@example.org",
                            "test-hash",
                            UserRole.TEACHER,
                            cpf
                    );

                    UUID id = users.saveAndFlush(user).getId();
                    createdUsers.add(id);
                })
        );

        assertSingleSuccess(results);
        assertThat(users.existsByCpf(cpf)).isTrue();
        assertThat(createdUsers).hasSize(1);
    }

    @Test
    void shouldAllowOnlyOneStudentWithSameCpfInSchool() throws Exception {
        String cpf = TestCpf.next();

        List<Boolean> results = race(WORKERS, index ->
                attemptUniqueInsert(() ->
                        saveStudent(firstSchool, "CPF-" + index, cpf)
                )
        );

        assertSingleSuccess(results);

        assertThat(
                students.findByInstitutionIdAndCpf(firstSchool, cpf)
        ).isPresent();

        assertThat(countStudents(firstSchool)).isEqualTo(1);
    }

    @Test
    void shouldAllowOnlyOneStudentWithSameEnrollment() throws Exception {
        String enrollment = "CONCURRENT-001";

        List<Boolean> results = race(WORKERS, index ->
                attemptUniqueInsert(() ->
                        saveStudent(
                                firstSchool,
                                index % 2 == 0
                                        ? enrollment
                                        : enrollment.toLowerCase(java.util.Locale.ROOT),
                                TestCpf.next()
                        )
                )
        );

        assertSingleSuccess(results);
        assertThat(countStudents(firstSchool)).isEqualTo(1);
    }

    @Test
    void shouldAllowSameRegistrationInDifferentInstitutions() throws Exception {
        String cpf = TestCpf.next();

        List<Boolean> results = race(2, index ->
                attemptUniqueInsert(() ->
                        saveStudent(
                                index == 0 ? firstSchool : secondSchool,
                                "SAME-001",
                                cpf
                        )
                )
        );

        assertThat(results).containsOnly(true);
        assertThat(countStudents(firstSchool)).isEqualTo(1);
        assertThat(countStudents(secondSchool)).isEqualTo(1);

        Student first = students.findByInstitutionIdAndCpf(firstSchool, cpf)
                .orElseThrow();

        Student second = students.findByInstitutionIdAndCpf(secondSchool, cpf)
                .orElseThrow();

        assertThat(first.getId()).isNotEqualTo(second.getId());

        assertThat(
                students.findByIdAndInstitutionId(first.getId(), secondSchool)
        ).isEmpty();

        assertThat(
                students.findByIdAndInstitutionId(second.getId(), firstSchool)
        ).isEmpty();
    }

    @Test
    void shouldRejectConcurrentStudentUpdates() throws Exception {
        UUID studentId = fixtures.insertStudent(firstSchool, "LOCK-001");

        Student initial = students.findById(studentId).orElseThrow();
        long initialVersion = initial.getVersion();

        CyclicBarrier loaded = new CyclicBarrier(WORKERS);

        List<Boolean> results = race(WORKERS, index -> {
            try {
                transaction.executeWithoutResult(status -> {
                    Student student = students
                            .findByIdAndInstitutionId(studentId, firstSchool)
                            .orElseThrow();

                    await(loaded);

                    student.update(
                            "Updated Student " + index,
                            null,
                            student.getBirthDate(),
                            student.getEnrollmentNumber(),
                            student.getSchoolYear(),
                            student.getGradeLevel(),
                            student.getClassName(),
                            student.getCpf()
                    );

                    students.saveAndFlush(student);
                });

                return true;
            } catch (OptimisticLockingFailureException exception) {
                return false;
            }
        });

        assertSingleSuccess(results);

        Student persisted = students.findById(studentId).orElseThrow();

        assertThat(persisted.getVersion()).isEqualTo(initialVersion + 1);
        assertThat(persisted.getFullName()).startsWith("Updated Student ");
    }

    @Test
    void shouldAllowOnlyOneActiveProfessionalLink() throws Exception {
        UUID studentId = fixtures.insertStudent(firstSchool, "LINK-001");
        UUID professionalId = createUser("TEACHER");
        UUID administratorId = createUser("ADMINISTRATOR");

        List<Boolean> results = race(WORKERS, index ->
                attemptUniqueInsert(() ->
                        insertLink(studentId, professionalId, administratorId)
                )
        );

        assertSingleSuccess(results);

        assertThat(
                links.existsByStudent_IdAndProfessional_IdAndActiveTrue(
                        studentId, professionalId
                )
        ).isTrue();

        Integer activeLinks = database.queryForObject("""
                SELECT COUNT(*)
                FROM student_professional_links
                WHERE student_id = ?
                  AND professional_user_id = ?
                  AND active = TRUE
                """,
                Integer.class,
                studentId,
                professionalId
        );

        assertThat(activeLinks).isEqualTo(1);
    }

    @Test
    void shouldRevokeProfessionalLinkOnlyOnce() throws Exception {
        UUID studentId = fixtures.insertStudent(firstSchool, "REVOKE-001");
        UUID professionalId = createUser("TEACHER");
        UUID administratorId = createUser("ADMINISTRATOR");

        UUID linkId = insertLink(studentId, professionalId, administratorId);

        List<Boolean> results = race(WORKERS, index ->
                Boolean.TRUE.equals(transaction.execute(status -> {
                    links.findByIdForUpdate(linkId, firstSchool).orElseThrow();

                    return database.update("""
                            UPDATE student_professional_links
                            SET active = FALSE,
                                ended_on = CURRENT_DATE,
                                ended_by_user_id = ?,
                                end_reason = 'Concurrent revocation test',
                                updated_at = CURRENT_TIMESTAMP
                            WHERE id = ?
                              AND active = TRUE
                            """,
                            administratorId,
                            linkId
                    ) == 1;
                }))
        );

        assertSingleSuccess(results);

        assertThat(
                links.existsByStudent_IdAndProfessional_IdAndActiveTrue(
                        studentId, professionalId
                )
        ).isFalse();

        assertThat(
                links.findByIdAndStudent_InstitutionId(linkId, secondSchool)
        ).isEmpty();
    }

    private UUID createSchool() {
        UUID id = UUID.randomUUID();

        database.update("""
                INSERT INTO institutions (id, name, email, city, state)
                VALUES (?, ?, ?, 'Blumenau', 'SC')
                """,
                id,
                "Concurrency School",
                id + "@example.org"
        );

        return id;
    }

    private UUID createUser(String role) {
        UUID id = fixtures.user(
                "Domain Test User",
                UUID.randomUUID() + "@example.org",
                "test-hash",
                role
        ).getId();

        createdUsers.add(id);
        return id;
    }

    private Student saveStudent(UUID institutionId, String enrollment, String cpf) {
        Student student = new Student(
                "Concurrent Student",
                null,
                LocalDate.of(2015, 1, 1),
                enrollment,
                2026,
                "5º ano",
                "Turma A",
                cpf
        );

        student.assignInstitution(institutionId);
        return students.saveAndFlush(student);
    }

    private UUID insertLink(UUID studentId, UUID professionalId, UUID administratorId) {
        UUID id = UUID.randomUUID();

        database.update("""
                INSERT INTO student_professional_links (
                    id,
                    student_id,
                    professional_user_id,
                    started_on,
                    active,
                    created_by_user_id
                )
                VALUES (?, ?, ?, CURRENT_DATE, TRUE, ?)
                """,
                id,
                studentId,
                professionalId,
                administratorId
        );

        return id;
    }

    private long countStudents(UUID institutionId) {
        return database.queryForObject("""
                SELECT COUNT(*)
                FROM students
                WHERE institution_id = ?
                """,
                Long.class,
                institutionId
        );
    }

    private boolean attemptUniqueInsert(Runnable operation) {
        try {
            transaction.executeWithoutResult(status -> operation.run());
            return true;
        } catch (DataIntegrityViolationException exception) {
            Throwable cause = exception.getMostSpecificCause();

            if (cause instanceof SQLException sql &&
                    "23505".equals(sql.getSQLState())) {
                return false;
            }
            throw exception;
        }
    }

    private void assertSingleSuccess(List<Boolean> results) {
        long successful = results.stream()
                .filter(Boolean::booleanValue)
                .count();

        assertThat(successful).isEqualTo(1);
    }

    private List<Boolean> race(int workers, IntFunction<Boolean> operation) throws Exception {
        CyclicBarrier barrier = new CyclicBarrier(workers);
        var executor = Executors.newFixedThreadPool(workers);
        List<Future<Boolean>> futures = new ArrayList<>();

        try {
            for (int i = 0; i < workers; i++) {
                int index = i;

                futures.add(executor.submit(() -> {
                    barrier.await(15, TimeUnit.SECONDS);
                    return operation.apply(index);
                }));
            }

            List<Boolean> results = new ArrayList<>();

            for (Future<Boolean> future : futures) {
                results.add(future.get(40, TimeUnit.SECONDS));
            }

            return results;
        } finally {
            executor.shutdownNow();

            if (!executor.awaitTermination(30, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Executor did not terminate");
            }
        }
    }

    private void await(CyclicBarrier barrier) {
        try {
            barrier.await(15, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}