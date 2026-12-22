package com.github.caetanoog18.conectatea.concurrency;

import com.github.caetanoog18.conectatea.TestcontainersConfiguration;
import com.github.caetanoog18.conectatea.student.infrastructure.cache.StudentCountCache;
import com.github.caetanoog18.conectatea.student.infrastructure.cache.StudentCountService;
import com.github.caetanoog18.conectatea.support.CryptoFixtures;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.security.jwt.secret=" +
                "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=",
        "app.bootstrap.admin.cpf=",
        "app.student-count-cache.enabled=true"
})
class StudentCountConcurrencyIntegrationTest {
    @Container
    static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse("redis:7.4-alpine"))
                    .withExposedPorts(6379);

    @DynamicPropertySource
    static void configureRedis(DynamicPropertyRegistry registry) {
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    @Autowired
    private StudentCountService counts;

    @Autowired
    private StudentCountCache cache;

    @Autowired
    private JdbcTemplate database;

    @Autowired
    private CryptoFixtures fixtures;

    private UUID firstSchool;
    private UUID secondSchool;

    @BeforeEach
    void setUp() {
        firstSchool = createSchool();
        secondSchool = createSchool();
    }

    @AfterEach
    void cleanUp() {
        database.update("""
                DELETE FROM students
                WHERE institution_id IN (?, ?)
                """, firstSchool, secondSchool);

        database.update("""
                DELETE FROM institutions
                WHERE id IN (?, ?)
                """, firstSchool, secondSchool);
    }

    @Test
    void shouldRefreshCountAfterStudentCreation() {
        assertThat(counts.count(firstSchool)).isZero();

        UUID previous = version(firstSchool);

        fixtures.insertStudent(firstSchool, "CACHE-001");

        UUID current = version(firstSchool);

        assertThat(current).isNotEqualTo(previous);
        assertThat(counts.count(firstSchool)).isEqualTo(1);
        assertThat(cache.find(firstSchool, current)).hasValue(1L);
    }

    @Test
    void shouldKeepSchoolCountsIsolated() {
        fixtures.insertStudent(firstSchool, "FIRST-001");
        fixtures.insertStudent(firstSchool, "FIRST-002");
        fixtures.insertStudent(secondSchool, "SECOND-001");

        assertThat(counts.count(firstSchool)).isEqualTo(2);
        assertThat(counts.count(secondSchool)).isEqualTo(1);

        UUID firstVersion = version(firstSchool);
        UUID secondVersion = version(secondSchool);

        assertThat(cache.find(firstSchool, firstVersion)).hasValue(2L);
        assertThat(cache.find(secondSchool, secondVersion)).hasValue(1L);
        assertThat(cache.find(secondSchool, firstVersion)).isEmpty();
        assertThat(cache.find(firstSchool, secondVersion)).isEmpty();
    }

    @Test
    void shouldIgnoreDelayedCacheWriteForOldVersion() throws Exception {
        UUID oldVersion = version(firstSchool);

        CountDownLatch readCompleted = new CountDownLatch(1);
        CountDownLatch allowWrite = new CountDownLatch(1);

        try (var executor = Executors.newSingleThreadExecutor()) {
            var delayedWrite = executor.submit(() -> {
                Long previousCount = database.queryForObject("""
                        SELECT COUNT(*)
                        FROM students
                        WHERE institution_id = ?
                        """,
                        Long.class,
                        firstSchool
                );

                readCompleted.countDown();

                if (!allowWrite.await(15, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Write timeout");
                }

                cache.store(firstSchool, oldVersion, previousCount);
                return previousCount;
            });

            try {
                assertThat(readCompleted.await(10, TimeUnit.SECONDS)).isTrue();

                fixtures.insertStudent(firstSchool, "DELAYED-001");

                assertThat(counts.count(firstSchool)).isEqualTo(1);
            } finally {
                allowWrite.countDown();
            }

            assertThat(delayedWrite.get(20, TimeUnit.SECONDS)).isZero();

            UUID currentVersion = version(firstSchool);

            assertThat(currentVersion).isNotEqualTo(oldVersion);
            assertThat(cache.find(firstSchool, oldVersion)).hasValue(0L);
            assertThat(cache.find(firstSchool, currentVersion)).hasValue(1L);
            assertThat(counts.count(firstSchool)).isEqualTo(1);
        }
    }

    @Test
    void shouldRefreshCountAfterStudentDeletion() {
        UUID studentId = fixtures.insertStudent(firstSchool, "DELETE-001");

        assertThat(counts.count(firstSchool)).isEqualTo(1);

        UUID previous = version(firstSchool);

        database.update("DELETE FROM students WHERE id = ?", studentId);

        assertThat(version(firstSchool)).isNotEqualTo(previous);
        assertThat(counts.count(firstSchool)).isZero();
    }

    private UUID version(UUID institutionId) {
        return database.queryForObject("""
                SELECT student_count_version
                FROM institutions
                WHERE id = ?
                """,
                UUID.class,
                institutionId
        );
    }

    private UUID createSchool() {
        UUID id = UUID.randomUUID();

        database.update("""
                INSERT INTO institutions (id, name, email, city, state)
                VALUES (?, ?, ?, 'Blumenau', 'SC')
                """,
                id,
                "Cache Concurrency School",
                id + "@example.org"
        );

        return id;
    }
}