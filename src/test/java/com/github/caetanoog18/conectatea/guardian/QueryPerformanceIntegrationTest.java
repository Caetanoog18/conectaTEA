package com.github.caetanoog18.conectatea.guardian;

import com.github.caetanoog18.conectatea.TestcontainersConfiguration;
import com.github.caetanoog18.conectatea.guardian.api.dto.StudentGuardianResponse;
import com.github.caetanoog18.conectatea.guardian.infrastructure.StudentGuardianRepository;
import com.github.caetanoog18.conectatea.student.infrastructure.StudentRepository;
import com.github.caetanoog18.conectatea.support.TestCpf;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.security.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=",
        "app.bootstrap.admin.cpf=",
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "logging.level.org.hibernate.stat=OFF"
})
@Transactional
@Sql("/school.sql")
class QueryPerformanceIntegrationTest {
    @Autowired
    private JdbcTemplate database;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private StudentGuardianRepository links;

    @Autowired
    private StudentRepository students;

    private UUID institutionId;
    private Statistics statistics;

    @BeforeEach
    void setUp() {
        institutionId = database.queryForObject(
                "SELECT id FROM institutions ORDER BY id LIMIT 1",
                UUID.class
        );

        statistics = entityManagerFactory
                .unwrap(SessionFactory.class)
                .getStatistics();
    }

    @Test
    void shouldLoadTwentyGuardiansWithOneStatement() {
        UUID studentId = insertStudent("PERF-PRIMARY");

        for (int index = 0; index < 20; index++) {
            UUID guardianId = insertGuardian(index);

            insertLink(studentId, guardianId);
        }

        resetStatistics();

        var responses = links
                .findAllByInstitutionIdAndStudent_IdOrderByGuardian_FullNameAsc(
                        institutionId,
                        studentId
                )
                .stream()
                .map(StudentGuardianResponse::from)
                .toList();

        assertThat(responses).hasSize(20);

        assertThat(responses)
                .allMatch(response ->
                        response.studentName() != null
                                && response.guardianName() != null
                );

        assertThat(statistics.getPrepareStatementCount())
                .isEqualTo(1L);
    }

    @Test
    void shouldLoadTwentyStudentsWithOneStatement() {
        UUID guardianId = insertGuardian(1);

        for (int index = 0; index < 20; index++) {
            UUID studentId = insertStudent("PERF-" + index);

            insertLink(studentId, guardianId);
        }

        resetStatistics();

        var responses = links
                .findAllByInstitutionIdAndGuardian_IdOrderByStudent_FullNameAsc(
                        institutionId,
                        guardianId
                )
                .stream()
                .map(StudentGuardianResponse::from)
                .toList();

        assertThat(responses).hasSize(20);

        assertThat(statistics.getPrepareStatementCount())
                .isEqualTo(1L);
    }

    @Test
    void shouldFindEnrollmentIgnoringCase() {
        insertStudent("PERF-CASE");

        resetStatistics();

        boolean exists = students
                .existsByInstitutionIdAndEnrollmentNumberIgnoreCase(
                        institutionId,
                        "perf-case"
                );

        assertThat(exists).isTrue();

        assertThat(statistics.getPrepareStatementCount())
                .isEqualTo(1L);
    }

    @Test
    void shouldExcludeCurrentStudentFromEnrollmentValidation() {
        UUID studentId = insertStudent("PERF-UPDATE");

        resetStatistics();

        boolean exists = students
                .existsByInstitutionIdAndEnrollmentNumberIgnoreCaseAndIdNot(
                        institutionId,
                        "perf-update",
                        studentId
                );

        assertThat(exists).isFalse();

        assertThat(statistics.getPrepareStatementCount())
                .isEqualTo(1L);
    }

    @Test
    void shouldRestrictEnrollmentLookupToInstitution() {
        insertStudent("PERF-ISOLATION");

        resetStatistics();

        boolean exists = students
                .existsByInstitutionIdAndEnrollmentNumberIgnoreCase(
                        UUID.randomUUID(),
                        "PERF-ISOLATION"
                );

        assertThat(exists).isFalse();
    }

    private void resetStatistics() {
        entityManager.flush();
        entityManager.clear();
        statistics.clear();
    }

    private UUID insertStudent(String enrollmentNumber) {
        UUID studentId = UUID.randomUUID();

        database.update("""
                INSERT INTO students (
                    id,
                    institution_id,
                    full_name,
                    birth_date,
                    enrollment_number,
                    school_year,
                    grade_level,
                    cpf,
                    active
                )
                VALUES (
                    ?, ?, ?, DATE '2015-01-01',
                    ?, 2026, '5º ano', ?, TRUE
                )
                """,
                studentId,
                institutionId,
                "Student " + enrollmentNumber,
                enrollmentNumber,
                TestCpf.next()
        );

        return studentId;
    }

    private UUID insertGuardian(int index) {
        UUID guardianId = UUID.randomUUID();

        database.update("""
                INSERT INTO guardians (
                    id,
                    institution_id,
                    full_name,
                    cpf,
                    phone,
                    active
                )
                VALUES (?, ?, ?, ?, ?, TRUE)
                """,
                guardianId,
                institutionId,
                "Guardian " + index,
                TestCpf.next(),
                "47999999999"
        );

        return guardianId;
    }

    private void insertLink(UUID studentId, UUID guardianId) {
        database.update("""
                INSERT INTO student_guardians (
                    id,
                    institution_id,
                    student_id,
                    guardian_id,
                    relationship,
                    legal_guardian,
                    primary_contact
                )
                VALUES (?, ?, ?, ?, 'OTHER', TRUE, FALSE)
                """,
                UUID.randomUUID(),
                institutionId,
                studentId,
                guardianId
        );
    }
}