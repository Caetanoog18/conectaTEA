package com.github.caetanoog18.conectatea.student.infrastructure;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class StudentPortraitRepository {

    private static final String FIND_PORTRAIT = """
            SELECT photo
            FROM student_portraits
            WHERE institution_id = ?
              AND student_id = ?
            """;

    private static final String SAVE_PORTRAIT = """
            INSERT INTO student_portraits (
                institution_id,
                student_id,
                photo
            )
            SELECT
                institution_id,
                id,
                ?
            FROM students
            WHERE institution_id = ?
              AND id = ?
            ON CONFLICT (institution_id, student_id)
            DO UPDATE
            SET photo = EXCLUDED.photo
            """;

    private static final String DELETE_PORTRAIT = """
            DELETE FROM student_portraits
            WHERE institution_id = ?
              AND student_id = ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public StudentPortraitRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Optional<byte[]> findByInstitutionIdAndStudentId(UUID institutionId, UUID studentId) {
        return jdbcTemplate.query(
                FIND_PORTRAIT,
                resultSet -> {
                    if (!resultSet.next()) {
                        return Optional.<byte[]>empty();
                    }

                    return Optional.of(
                            resultSet.getBytes("photo")
                    );
                },
                institutionId,
                studentId
        );
    }

    public boolean save(UUID institutionId, UUID studentId, byte[] photo) {
        int affectedRows = jdbcTemplate.update(
                SAVE_PORTRAIT,
                photo,
                institutionId,
                studentId
        );

        return affectedRows == 1;
    }

    public boolean deleteByInstitutionIdAndStudentId(UUID institutionId, UUID studentId) {
        int affectedRows = jdbcTemplate.update(
                DELETE_PORTRAIT,
                institutionId,
                studentId
        );

        return affectedRows == 1;
    }
}