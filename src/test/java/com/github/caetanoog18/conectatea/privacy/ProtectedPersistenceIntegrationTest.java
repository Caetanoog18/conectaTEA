package com.github.caetanoog18.conectatea.privacy;

import com.github.caetanoog18.conectatea.TestcontainersConfiguration;
import com.github.caetanoog18.conectatea.privacy.crypto.DataLookupService;
import com.github.caetanoog18.conectatea.student.domain.Student;
import com.github.caetanoog18.conectatea.student.infrastructure.StudentRepository;
import com.github.caetanoog18.conectatea.support.CryptoFixtures;
import com.github.caetanoog18.conectatea.support.TestCpf;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "app.security.jwt.secret=" +
                "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=",
        "app.bootstrap.admin.cpf="
})
@Import(TestcontainersConfiguration.class)
@Transactional
@Sql("/school.sql")
class ProtectedPersistenceIntegrationTest {

    @Autowired
    private StudentRepository students;

    @Autowired
    private CryptoFixtures fixtures;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private DataLookupService lookup;

    @Test
    void shouldPersistEncryptedStudent() {

        Student student = createStudent();

        byte[] encrypted = jdbc.queryForObject("""
                SELECT full_name_encrypted
                FROM students
                WHERE id = ?
                """,
                byte[].class,
                student.getId()
        );

        assertThat(encrypted).isNotNull();

        assertThat(encrypted.length)
                .isGreaterThan(33);
    }

    @Test
    void shouldRecoverStudentAfterClearingPersistenceContext() {

        Student student = createStudent();

        UUID id = student.getId();

        String cpf = student.getCpf();

        entityManager.flush();

        entityManager.clear();

        Student recovered = students.findById(id)
                .orElseThrow();

        assertThat(recovered.getFullName())
                .isEqualTo("Estudante protegido");

        assertThat(recovered.getPreferredName())
                .isEqualTo("Estudante");

        assertThat(recovered.getCpf())
                .isEqualTo(cpf);

        assertThat(recovered.getBirthDate())
                .isEqualTo(LocalDate.of(2015, 3, 12));
    }

    @Test
    void shouldUpdateOnlyProtectedAttribute() {

        Student student = createStudent();

        UUID id = student.getId();

        student.update(
                "Estudante protegido",
                "Novo nome",
                student.getBirthDate(),
                student.getEnrollmentNumber(),
                student.getSchoolYear(),
                student.getGradeLevel(),
                student.getClassName(),
                student.getCpf()
        );

        students.saveAndFlush(student);

        entityManager.clear();

        Student recovered = students.findById(id)
                .orElseThrow();

        assertThat(recovered.getPreferredName())
                .isEqualTo("Novo nome");
    }

    @Test
    void shouldStoreCorrectCpfLookup() {

        Student student = createStudent();

        byte[] index = jdbc.queryForObject("""
                SELECT cpf_lookup
                FROM students
                WHERE id = ?
                """,
                byte[].class,
                student.getId()
        );

        assertThat(index).containsExactly(
                lookup.cpfIndex(
                        student.getInstitutionId(),
                        student.getCpf()
                )
        );
    }

    @Test
    void shouldFindEnrollmentIgnoringCase() {

        Student student = createStudent();

        entityManager.clear();

        boolean exists = students
                .existsByInstitutionIdAndEnrollmentNumberIgnoreCase(
                        student.getInstitutionId(),
                        student.getEnrollmentNumber()
                                .toLowerCase()
                );

        assertThat(exists).isTrue();
    }

    @Test
    void shouldRejectLookupFromAnotherInstitution() {

        Student student = createStudent();

        boolean exists = students
                .existsByInstitutionIdAndCpf(
                        UUID.randomUUID(),
                        student.getCpf()
                );

        assertThat(exists).isFalse();
    }

    @Test
    void shouldRemoveOriginalColumns() {

        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*)::integer
                FROM information_schema.columns
                WHERE table_schema = 'public'
                  AND table_name = 'students'
                  AND column_name IN (
                      'cpf',
                      'full_name',
                      'preferred_name',
                      'birth_date',
                      'enrollment_number'
                  )
                """,
                Integer.class
        );

        assertThat(count).isZero();
    }

    private Student createStudent() {

        Student student = fixtures.student(
                "Estudante protegido",
                "Estudante",
                LocalDate.of(2015, 3, 12),
                "PROTECTED-" + UUID.randomUUID(),
                2026,
                "5º ano",
                "Turma A",
                TestCpf.next()
        );

        return students.saveAndFlush(student);
    }
}