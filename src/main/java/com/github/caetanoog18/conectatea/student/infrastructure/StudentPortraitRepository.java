package com.github.caetanoog18.conectatea.student.infrastructure;

import com.github.caetanoog18.conectatea.privacy.protection.StudentPortraitProtection;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class StudentPortraitRepository {
    private static final String FIND_PORTRAIT = """
            SELECT photo, photo_encrypted
            FROM student_portraits
            WHERE institution_id = ?
              AND student_id = ?
            """;

    private static final String SAVE_PORTRAIT = """
            INSERT INTO student_portraits (
                institution_id,
                student_id,
                photo,
                photo_encrypted
            )
            SELECT
                institution_id,
                id,
                ?,
                ?
            FROM students
            WHERE institution_id = ?
              AND id = ?
            ON CONFLICT (institution_id, student_id)
            DO UPDATE SET
                photo = EXCLUDED.photo,
                photo_encrypted = EXCLUDED.photo_encrypted
            """;

    private static final String DELETE_PORTRAIT = """
            DELETE FROM student_portraits
            WHERE institution_id = ?
              AND student_id = ?
            """;

    private final JdbcTemplate jdbcTemplate;

    private final StudentPortraitProtection protection;

    @Autowired
    public StudentPortraitRepository(
            JdbcTemplate jdbcTemplate,
            ObjectProvider<StudentPortraitProtection> provider
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.protection = provider.getIfAvailable();
    }

    public StudentPortraitRepository(
            JdbcTemplate jdbcTemplate
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.protection = null;
    }

    public Optional<byte[]> findByInstitutionIdAndStudentId(
            UUID institutionId,
            UUID studentId
    ) {
        return jdbcTemplate.query(
                FIND_PORTRAIT,
                resultSet -> {
                    if (!resultSet.next()) {
                        return Optional.<byte[]>empty();
                    }

                    byte[] encrypted =
                            resultSet.getBytes("photo_encrypted");

                    if (encrypted != null) {
                        if (protection == null) {
                            throw new IllegalStateException(
                                    "Portrait encryption key unavailable"
                            );
                        }

                        return Optional.of(
                                protection.decrypt(
                                        institutionId,
                                        studentId,
                                        encrypted
                                )
                        );
                    }

                    return Optional.ofNullable(
                            resultSet.getBytes("photo")
                    );
                },
                institutionId,
                studentId
        );
    }

    public boolean save(
            UUID institutionId,
            UUID studentId,
            byte[] photo
    ) {
        byte[] encrypted = protection == null
                ? null
                : protection.encrypt(
                institutionId,
                studentId,
                photo
        );

        int affectedRows = jdbcTemplate.update(
                SAVE_PORTRAIT,
                photo,
                encrypted,
                institutionId,
                studentId
        );

        return affectedRows == 1;
    }

    public boolean deleteByInstitutionIdAndStudentId(UUID institutionId, UUID studentId) {
        return jdbcTemplate.update(
                DELETE_PORTRAIT,
                institutionId,
                studentId
        ) == 1;
    }
}