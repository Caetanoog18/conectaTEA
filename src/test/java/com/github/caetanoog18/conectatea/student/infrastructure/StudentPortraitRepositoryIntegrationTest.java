package com.github.caetanoog18.conectatea.student.infrastructure;

import com.github.caetanoog18.conectatea.TestcontainersConfiguration;
import com.github.caetanoog18.conectatea.student.domain.Student;
import com.github.caetanoog18.conectatea.support.TestCpf;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.security.jwt.secret=" +
                "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=",
        "app.bootstrap.admin.cpf="
})
@Transactional
class StudentPortraitRepositoryIntegrationTest {

    @Autowired
    private StudentPortraitRepository portraitRepository;

    @Autowired
    private StudentRepository studentRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID institutionId;
    private UUID anotherInstitutionId;
    private UUID studentId;

    @BeforeEach
    void setUp() {
        institutionId = createInstitution("Primary School");

        anotherInstitutionId = createInstitution(
                "Secondary School"
        );

        studentId = createStudent(institutionId);
    }

    @Test
    void shouldSaveAndRetrievePortrait() {
        byte[] photo = {1, 2, 3, 4};

        boolean saved = portraitRepository.save(
                institutionId,
                studentId,
                photo
        );

        Optional<byte[]> result =
                portraitRepository.findByInstitutionIdAndStudentId(
                        institutionId,
                        studentId
                );

        assertThat(saved).isTrue();

        assertThat(result).isPresent();

        assertThat(result.orElseThrow())
                .containsExactly(photo);
    }

    @Test
    void shouldReturnEmptyWhenPortraitDoesNotExist() {
        Optional<byte[]> result =
                portraitRepository.findByInstitutionIdAndStudentId(
                        institutionId,
                        studentId
                );

        assertThat(result).isEmpty();
    }

    @Test
    void shouldUpdateExistingPortraitWithoutCreatingDuplicates() {
        byte[] original = {1, 2, 3};

        byte[] updated = {4, 5, 6};

        assertThat(
                portraitRepository.save(
                        institutionId,
                        studentId,
                        original
                )
        ).isTrue();

        assertThat(
                portraitRepository.save(
                        institutionId,
                        studentId,
                        updated
                )
        ).isTrue();

        byte[] result = portraitRepository
                .findByInstitutionIdAndStudentId(
                        institutionId,
                        studentId
                )
                .orElseThrow();

        assertThat(result).containsExactly(updated);

        assertThat(countPortraits(studentId)).isEqualTo(1);
    }

    @Test
    void shouldDeletePortrait() {
        portraitRepository.save(
                institutionId,
                studentId,
                new byte[]{1, 2, 3}
        );

        boolean deleted =
                portraitRepository.deleteByInstitutionIdAndStudentId(
                        institutionId,
                        studentId
                );

        assertThat(deleted).isTrue();

        assertThat(
                portraitRepository.findByInstitutionIdAndStudentId(
                        institutionId,
                        studentId
                )
        ).isEmpty();
    }

    @Test
    void shouldAllowRepeatedDeletion() {
        portraitRepository.save(
                institutionId,
                studentId,
                new byte[]{1, 2, 3}
        );

        boolean firstDeletion =
                portraitRepository.deleteByInstitutionIdAndStudentId(
                        institutionId,
                        studentId
                );

        boolean secondDeletion =
                portraitRepository.deleteByInstitutionIdAndStudentId(
                        institutionId,
                        studentId
                );

        assertThat(firstDeletion).isTrue();
        assertThat(secondDeletion).isFalse();

        assertThat(countPortraits(studentId)).isZero();
    }

    @Test
    void shouldNotReadPortraitFromAnotherInstitution() {
        portraitRepository.save(
                institutionId,
                studentId,
                new byte[]{1, 2, 3}
        );

        Optional<byte[]> result =
                portraitRepository.findByInstitutionIdAndStudentId(
                        anotherInstitutionId,
                        studentId
                );

        assertThat(result).isEmpty();
    }

    @Test
    void shouldNotSavePortraitForAnotherInstitution() {
        boolean saved = portraitRepository.save(
                anotherInstitutionId,
                studentId,
                new byte[]{1, 2, 3}
        );

        assertThat(saved).isFalse();

        assertThat(countPortraits(studentId)).isZero();
    }

    @Test
    void shouldNotOverwritePortraitFromAnotherInstitution() {
        byte[] original = {1, 2, 3};

        portraitRepository.save(
                institutionId,
                studentId,
                original
        );

        boolean updated = portraitRepository.save(
                anotherInstitutionId,
                studentId,
                new byte[]{4, 5, 6}
        );

        byte[] result = portraitRepository
                .findByInstitutionIdAndStudentId(
                        institutionId,
                        studentId
                )
                .orElseThrow();

        assertThat(updated).isFalse();

        assertThat(result).containsExactly(original);

        assertThat(countPortraits(studentId)).isEqualTo(1);
    }

    @Test
    void shouldNotDeletePortraitFromAnotherInstitution() {
        byte[] photo = {1, 2, 3};

        portraitRepository.save(
                institutionId,
                studentId,
                photo
        );

        boolean deleted =
                portraitRepository.deleteByInstitutionIdAndStudentId(
                        anotherInstitutionId,
                        studentId
                );

        assertThat(deleted).isFalse();

        byte[] result = portraitRepository
                .findByInstitutionIdAndStudentId(
                        institutionId,
                        studentId
                )
                .orElseThrow();

        assertThat(result).containsExactly(photo);
    }

    @Test
    void shouldRejectCrossInstitutionAssociationAtDatabaseLevel() {
        assertThatThrownBy(() ->
                jdbcTemplate.update(
                        """
                        INSERT INTO student_portraits (
                            institution_id,
                            student_id,
                            photo_encrypted
                        )
                        VALUES (?, ?, ?)
                        """,
                        anotherInstitutionId,
                        studentId,
                        new byte[]{1, 2, 3}
                )
        )
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasStackTraceContaining(
                        "fk_student_portraits_institution_student"
                );
    }

    @Test
    void shouldDeletePortraitWhenStudentIsDeleted() {
        portraitRepository.save(
                institutionId,
                studentId,
                new byte[]{1, 2, 3}
        );

        assertThat(countPortraits(studentId)).isEqualTo(1);

        studentRepository.deleteById(studentId);

        studentRepository.flush();

        assertThat(countPortraits(studentId)).isZero();
    }

    @Test
    void shouldRejectPortraitForUnknownStudent() {
        UUID unknownStudentId = UUID.randomUUID();

        boolean saved = portraitRepository.save(
                institutionId,
                unknownStudentId,
                new byte[]{1, 2, 3}
        );

        assertThat(saved).isFalse();

        assertThat(countPortraits(unknownStudentId)).isZero();
    }

    private UUID createInstitution(String name) {
        UUID id = UUID.randomUUID();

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
                id,
                name,
                id + "@example.org",
                "Blumenau",
                "SC"
        );

        return id;
    }

    private UUID createStudent(UUID schoolId) {
        Student student = new Student(
                "Estudante de teste",
                "Estudante",
                LocalDate.of(2018, 7, 17),
                "MAT-" + UUID.randomUUID(),
                2026,
                "2 ano",
                "Turma A",
                TestCpf.next()
        );

        student.assignInstitution(schoolId);

        return studentRepository
                .saveAndFlush(student)
                .getId();
    }

    private long countPortraits(UUID id) {
        Long count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM student_portraits
                WHERE student_id = ?
                """,
                Long.class,
                id
        );

        return count == null ? 0L : count;
    }
}