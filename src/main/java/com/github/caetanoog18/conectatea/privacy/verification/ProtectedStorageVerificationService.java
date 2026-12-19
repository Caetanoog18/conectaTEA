package com.github.caetanoog18.conectatea.privacy.verification;

import com.github.caetanoog18.conectatea.privacy.crypto.DataLookupService;
import com.github.caetanoog18.conectatea.privacy.protection.FieldProtectionService;
import com.github.caetanoog18.conectatea.privacy.protection.ProtectedField;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import static com.github.caetanoog18.conectatea.privacy.protection.ProtectedField.*;

@Service
@ConditionalOnProperty(
        prefix = "app.privacy",
        name = "enabled",
        havingValue = "true"
)
public class ProtectedStorageVerificationService {

    private final JdbcTemplate jdbc;

    private final FieldProtectionService protection;

    private final DataLookupService lookup;

    public ProtectedStorageVerificationService(
            JdbcTemplate jdbc,
            FieldProtectionService protection,
            DataLookupService lookup
    ) {
        this.jdbc = jdbc;
        this.protection = protection;
        this.lookup = lookup;
    }

    @Transactional(
            readOnly = true,
            isolation = Isolation.REPEATABLE_READ
    )
    public long verify() {

        long verified = 0;

        verified += verifyObservations();

        verified += verifyDocuments();

        verified += verifyPortraits();

        verified += verifyStudents();

        verified += verifyGuardians();

        verified += verifyUsers();

        return verified;
    }

    private long verifyObservations() {

        var rows = jdbc.queryForList("""
                SELECT
                    o.id,
                    s.institution_id,
                    o.title,
                    o.title_encrypted,
                    o.content,
                    o.content_encrypted
                FROM observations o
                JOIN students s
                  ON s.id = o.student_id
                """);

        for (var row : rows) {

            UUID id = (UUID) row.get("id");

            UUID school =
                    (UUID) row.get("institution_id");

            verifyText(
                    row,
                    school,
                    id,
                    "title",
                    OBSERVATION_TITLE
            );

            verifyText(
                    row,
                    school,
                    id,
                    "content",
                    OBSERVATION_CONTENT
            );
        }

        return rows.size();
    }

    private long verifyDocuments() {

        var ids = jdbc.queryForList(
                "SELECT id FROM medical_documents",
                UUID.class
        );

        for (UUID id : ids) {

            var row = jdbc.queryForMap("""
                    SELECT
                        s.institution_id,
                        d.title,
                        d.title_encrypted,
                        d.content,
                        d.content_encrypted,
                        d.size_bytes
                    FROM medical_documents d
                    JOIN students s
                      ON s.id = d.student_id
                    WHERE d.id = ?
                    """,
                    id
            );

            UUID school =
                    (UUID) row.get("institution_id");

            verifyText(
                    row,
                    school,
                    id,
                    "title",
                    MEDICAL_DOCUMENT_TITLE
            );

            verifyBinary(
                    school,
                    id,
                    MEDICAL_DOCUMENT_CONTENT,
                    (byte[]) row.get("content"),
                    (byte[]) row.get("content_encrypted")
            );

            byte[] original =
                    (byte[]) row.get("content");

            long size =
                    ((Number) row.get("size_bytes")).longValue();

            if (original.length != size) {
                fail();
            }
        }

        return ids.size();
    }

    private long verifyPortraits() {

        var rows = jdbc.queryForList("""
                SELECT institution_id, student_id
                FROM student_portraits
                """);

        for (var row : rows) {

            UUID school =
                    (UUID) row.get("institution_id");

            UUID student =
                    (UUID) row.get("student_id");

            var photo = jdbc.queryForMap("""
                    SELECT photo, photo_encrypted
                    FROM student_portraits
                    WHERE institution_id = ?
                      AND student_id = ?
                    """,
                    school,
                    student
            );

            verifyBinary(
                    school,
                    student,
                    STUDENT_PORTRAIT,
                    (byte[]) photo.get("photo"),
                    (byte[]) photo.get("photo_encrypted")
            );
        }

        return rows.size();
    }

    private long verifyStudents() {

        var rows = jdbc.queryForList("""
                SELECT
                    id,
                    institution_id,
                    cpf,
                    cpf_encrypted,
                    cpf_lookup,
                    full_name,
                    full_name_encrypted,
                    preferred_name,
                    preferred_name_encrypted,
                    birth_date,
                    birth_date_encrypted,
                    enrollment_number,
                    enrollment_number_encrypted,
                    enrollment_number_lookup
                FROM students
                """);

        for (var row : rows) {

            UUID id = (UUID) row.get("id");

            UUID school =
                    (UUID) row.get("institution_id");

            verifyText(
                    row, school, id,
                    "cpf", STUDENT_CPF
            );

            verifyText(
                    row, school, id,
                    "full_name", STUDENT_FULL_NAME
            );

            verifyText(
                    row, school, id,
                    "preferred_name", STUDENT_PREFERRED_NAME
            );

            verifyText(
                    row, school, id,
                    "birth_date", STUDENT_BIRTH_DATE
            );

            verifyText(
                    row, school, id,
                    "enrollment_number", STUDENT_ENROLLMENT
            );

            verifyIndex(
                    lookup.cpfIndex(
                            school,
                            (String) row.get("cpf")
                    ),
                    (byte[]) row.get("cpf_lookup")
            );

            verifyIndex(
                    lookup.enrollmentIndex(
                            school,
                            (String) row.get("enrollment_number")
                    ),
                    (byte[]) row.get("enrollment_number_lookup")
            );
        }

        return rows.size();
    }

    private long verifyGuardians() {

        var rows = jdbc.queryForList("""
                SELECT
                    id,
                    institution_id,
                    cpf,
                    cpf_encrypted,
                    cpf_lookup,
                    full_name,
                    full_name_encrypted,
                    email,
                    email_encrypted,
                    phone,
                    phone_encrypted
                FROM guardians
                """);

        for (var row : rows) {

            UUID id = (UUID) row.get("id");

            UUID school =
                    (UUID) row.get("institution_id");

            verifyText(
                    row, school, id,
                    "cpf", GUARDIAN_CPF
            );

            verifyText(
                    row, school, id,
                    "full_name", GUARDIAN_FULL_NAME
            );

            verifyText(
                    row, school, id,
                    "email", GUARDIAN_EMAIL
            );

            verifyText(
                    row, school, id,
                    "phone", GUARDIAN_PHONE
            );

            verifyIndex(
                    lookup.cpfIndex(
                            school,
                            (String) row.get("cpf")
                    ),
                    (byte[]) row.get("cpf_lookup")
            );
        }

        return rows.size();
    }

    private long verifyUsers() {

        var rows = jdbc.queryForList("""
                SELECT
                    id,
                    cpf,
                    cpf_encrypted,
                    cpf_lookup,
                    full_name,
                    full_name_encrypted,
                    email,
                    email_encrypted,
                    email_lookup
                FROM users
                """);

        UUID scope =
                FieldProtectionService.GLOBAL_SCOPE;

        for (var row : rows) {

            UUID id = (UUID) row.get("id");

            verifyText(
                    row, scope, id,
                    "cpf", USER_CPF
            );

            verifyText(
                    row, scope, id,
                    "full_name", USER_FULL_NAME
            );

            verifyText(
                    row, scope, id,
                    "email", USER_EMAIL
            );

            verifyIndex(
                    lookup.cpfIndex(
                            scope,
                            (String) row.get("cpf")
                    ),
                    (byte[]) row.get("cpf_lookup")
            );

            verifyIndex(
                    lookup.emailIndex(
                            (String) row.get("email")
                    ),
                    (byte[]) row.get("email_lookup")
            );
        }

        return rows.size();
    }

    private void verifyText(
            Map<String, Object> row,
            UUID school,
            UUID id,
            String column,
            ProtectedField field
    ) {

        Object originalValue = row.get(column);

        String original = originalValue == null
                ? null
                : originalValue.toString();

        byte[] encrypted =
                (byte[]) row.get(column + "_encrypted");

        String recovered = protection.recoverText(
                school,
                id,
                field,
                encrypted
        );

        if (!Objects.equals(original, recovered)) {
            fail();
        }
    }

    private void verifyBinary(
            UUID school,
            UUID id,
            ProtectedField field,
            byte[] original,
            byte[] encrypted
    ) {

        if (original == null || encrypted == null) {
            fail();
        }

        byte[] recovered = protection.recoverBytes(
                school,
                id,
                field,
                encrypted
        );

        if (!MessageDigest.isEqual(original, recovered)) {
            fail();
        }
    }

    private void verifyIndex(byte[] expected, byte[] actual) {

        if (actual == null
                || !MessageDigest.isEqual(expected, actual)) {
            fail();
        }
    }

    private void fail() {
        throw new IllegalStateException("Protected storage verification failed");
    }
}