package com.github.caetanoog18.conectatea.privacy.migration;

import com.github.caetanoog18.conectatea.privacy.protection.FieldProtectionService;
import com.github.caetanoog18.conectatea.privacy.protection.ProtectedField;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.util.Objects;
import java.util.UUID;

import static com.github.caetanoog18.conectatea.privacy.protection.ProtectedField.*;

@Service
@ConditionalOnProperty(
        prefix = "app.privacy",
        name = "enabled",
        havingValue = "true"
)
public class ProtectedDataMigrationService {
    private final JdbcTemplate jdbc;
    private final FieldProtectionService protection;

    public ProtectedDataMigrationService(JdbcTemplate jdbc, FieldProtectionService protection) {
        this.jdbc = jdbc;
        this.protection = protection;
    }

    @Transactional
    public long migrate() {

        jdbc.execute("""
                LOCK TABLE
                    users,
                    students,
                    guardians,
                    observations,
                    medical_documents,
                    student_portraits
                IN SHARE ROW EXCLUSIVE MODE
                """);

        UUID migrationId = UUID.randomUUID();

        jdbc.update("""
                INSERT INTO data_protection_migrations (
                    id,
                    operation,
                    started_at,
                    key_version
                )
                VALUES (?, ?, CURRENT_TIMESTAMP, ?)
                """,
                migrationId,
                "ENCRYPT_LEGACY_DATA",
                protection.activeKeyVersion()
        );

        long total = 0;

        total += migrateObservations();
        total += migrateDocuments();
        total += migratePortraits();
        total += migrateStudents();
        total += migrateGuardians();
        total += migrateUsers();

        jdbc.update("""
                UPDATE data_protection_migrations
                SET completed_at = CURRENT_TIMESTAMP,
                    processed_records = ?
                WHERE id = ?
                """,
                total,
                migrationId
        );

        return total;
    }

    private long migrateObservations() {
        var ids = jdbc.queryForList(
                "SELECT id FROM observations ORDER BY id",
                UUID.class
        );

        for (UUID id : ids) {

            var row = jdbc.queryForMap("""
                    SELECT
                        s.institution_id,
                        o.title,
                        o.content
                    FROM observations o
                    JOIN students s ON s.id = o.student_id
                    WHERE o.id = ?
                    """,
                    id
            );

            UUID school = (UUID) row.get("institution_id");

            byte[] title = text(
                    school,
                    id,
                    OBSERVATION_TITLE,
                    (String) row.get("title")
            );

            byte[] content = text(
                    school,
                    id,
                    OBSERVATION_CONTENT,
                    (String) row.get("content")
            );

            requireOne(jdbc.update("""
                    UPDATE observations
                    SET title_encrypted = ?,
                        content_encrypted = ?
                    WHERE id = ?
                    """,
                    title,
                    content,
                    id
            ));
        }

        return ids.size();
    }

    private long migrateDocuments() {
        var ids = jdbc.queryForList(
                "SELECT id FROM medical_documents ORDER BY id",
                UUID.class
        );

        for (UUID id : ids) {

            var row = jdbc.queryForMap("""
                    SELECT
                        s.institution_id,
                        d.title,
                        d.content,
                        d.size_bytes
                    FROM medical_documents d
                    JOIN students s ON s.id = d.student_id
                    WHERE d.id = ?
                    """,
                    id
            );

            UUID school = (UUID) row.get("institution_id");

            byte[] original = (byte[]) row.get("content");

            long size = ((Number) row.get("size_bytes"))
                    .longValue();

            if (original.length != size) {
                throw new IllegalStateException(
                        "Invalid medical document size"
                );
            }

            byte[] title = text(
                    school,
                    id,
                    MEDICAL_DOCUMENT_TITLE,
                    (String) row.get("title")
            );

            byte[] content = binary(
                    school,
                    id,
                    MEDICAL_DOCUMENT_CONTENT,
                    original
            );

            requireOne(jdbc.update("""
                    UPDATE medical_documents
                    SET title_encrypted = ?,
                        content_encrypted = ?
                    WHERE id = ?
                    """,
                    title,
                    content,
                    id
            ));
        }

        return ids.size();
    }

    private long migratePortraits() {

        var records = jdbc.queryForList("""
                SELECT institution_id, student_id
                FROM student_portraits
                ORDER BY institution_id, student_id
                """);

        for (var record : records) {

            UUID school = (UUID) record.get("institution_id");

            UUID student = (UUID) record.get("student_id");

            byte[] photo = jdbc.queryForObject("""
                    SELECT photo
                    FROM student_portraits
                    WHERE institution_id = ?
                      AND student_id = ?
                    """,
                    byte[].class,
                    school,
                    student
            );

            byte[] encrypted = binary(
                    school,
                    student,
                    STUDENT_PORTRAIT,
                    Objects.requireNonNull(photo)
            );

            requireOne(jdbc.update("""
                    UPDATE student_portraits
                    SET photo_encrypted = ?
                    WHERE institution_id = ?
                      AND student_id = ?
                    """,
                    encrypted,
                    school,
                    student
            ));
        }

        return records.size();
    }

    private long migrateStudents() {

        var ids = jdbc.queryForList(
                "SELECT id FROM students ORDER BY id",
                UUID.class
        );

        for (UUID id : ids) {

            var row = jdbc.queryForMap("""
                    SELECT
                        institution_id,
                        cpf,
                        full_name,
                        preferred_name,
                        birth_date,
                        enrollment_number
                    FROM students
                    WHERE id = ?
                    """,
                    id
            );

            UUID school = (UUID) row.get("institution_id");

            String cpf = (String) row.get("cpf");

            requireOne(jdbc.update("""
                    UPDATE students
                    SET cpf_encrypted = ?,
                        cpf_lookup = ?,
                        full_name_encrypted = ?,
                        preferred_name_encrypted = ?,
                        birth_date_encrypted = ?,
                        enrollment_number_encrypted = ?
                    WHERE id = ?
                    """,
                    text(school, id, STUDENT_CPF, cpf),
                    protection.cpfIndex(school, cpf),
                    text(
                            school,
                            id,
                            STUDENT_FULL_NAME,
                            (String) row.get("full_name")
                    ),
                    text(
                            school,
                            id,
                            STUDENT_PREFERRED_NAME,
                            (String) row.get("preferred_name")
                    ),
                    text(
                            school,
                            id,
                            STUDENT_BIRTH_DATE,
                            row.get("birth_date").toString()
                    ),
                    text(
                            school,
                            id,
                            STUDENT_ENROLLMENT,
                            (String) row.get("enrollment_number")
                    ),
                    id
            ));
        }

        return ids.size();
    }

    private long migrateGuardians() {

        var ids = jdbc.queryForList(
                "SELECT id FROM guardians ORDER BY id",
                UUID.class
        );

        for (UUID id : ids) {

            var row = jdbc.queryForMap("""
                    SELECT
                        institution_id,
                        cpf,
                        full_name,
                        email,
                        phone
                    FROM guardians
                    WHERE id = ?
                    """,
                    id
            );

            UUID school = (UUID) row.get("institution_id");

            String cpf = (String) row.get("cpf");

            requireOne(jdbc.update("""
                    UPDATE guardians
                    SET cpf_encrypted = ?,
                        cpf_lookup = ?,
                        full_name_encrypted = ?,
                        email_encrypted = ?,
                        phone_encrypted = ?
                    WHERE id = ?
                    """,
                    text(school, id, GUARDIAN_CPF, cpf),
                    protection.cpfIndex(school, cpf),
                    text(
                            school,
                            id,
                            GUARDIAN_FULL_NAME,
                            (String) row.get("full_name")
                    ),
                    text(
                            school,
                            id,
                            GUARDIAN_EMAIL,
                            (String) row.get("email")
                    ),
                    text(
                            school,
                            id,
                            GUARDIAN_PHONE,
                            (String) row.get("phone")
                    ),
                    id
            ));
        }

        return ids.size();
    }

    private long migrateUsers() {

        var ids = jdbc.queryForList(
                "SELECT id FROM users ORDER BY id",
                UUID.class
        );

        UUID scope = FieldProtectionService.GLOBAL_SCOPE;

        for (UUID id : ids) {

            var row = jdbc.queryForMap("""
                    SELECT cpf, full_name, email
                    FROM users
                    WHERE id = ?
                    """,
                    id
            );

            String cpf = (String) row.get("cpf");

            requireOne(jdbc.update("""
                    UPDATE users
                    SET cpf_encrypted = ?,
                        cpf_lookup = ?,
                        full_name_encrypted = ?,
                        email_encrypted = ?
                    WHERE id = ?
                    """,
                    text(scope, id, USER_CPF, cpf),
                    protection.cpfIndex(scope, cpf),
                    text(
                            scope,
                            id,
                            USER_FULL_NAME,
                            (String) row.get("full_name")
                    ),
                    text(
                            scope,
                            id,
                            USER_EMAIL,
                            (String) row.get("email")
                    ),
                    id
            ));
        }

        return ids.size();
    }

    private byte[] text(
            UUID institutionId,
            UUID recordId,
            ProtectedField field,
            String original
    ) {
        if (original == null) {
            return null;
        }

        byte[] encrypted = protection.protectText(
                institutionId,
                recordId,
                field,
                original
        );

        String recovered = protection.recoverText(
                institutionId,
                recordId,
                field,
                encrypted
        );

        if (!original.equals(recovered)) {
            throw new IllegalStateException(
                    "Text migration verification failed"
            );
        }

        return encrypted;
    }

    private byte[] binary(
            UUID institutionId,
            UUID recordId,
            ProtectedField field,
            byte[] original
    ) {
        byte[] encrypted = protection.protectBytes(
                institutionId,
                recordId,
                field,
                original
        );

        byte[] recovered = protection.recoverBytes(
                institutionId,
                recordId,
                field,
                encrypted
        );

        if (!MessageDigest.isEqual(original, recovered)) {
            throw new IllegalStateException("Binary migration verification failed");
        }

        return encrypted;
    }

    private void requireOne(int affectedRows) {
        if (affectedRows != 1) {
            throw new IllegalStateException("Unexpected migration update count");
        }
    }
}