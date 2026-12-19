package com.github.caetanoog18.conectatea.privacy.migration;

import com.github.caetanoog18.conectatea.privacy.crypto.DataLookupService;
import com.github.caetanoog18.conectatea.privacy.protection.FieldProtectionService;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.util.UUID;

@Service
@ConditionalOnProperty(
        prefix = "app.privacy",
        name = "enabled",
        havingValue = "true"
)
public class SensitiveLookupMigrationService {
    private final JdbcTemplate jdbc;
    private final DataLookupService lookup;
    private final FieldProtectionService protection;

    public SensitiveLookupMigrationService(
            JdbcTemplate jdbc,
            DataLookupService lookup,
            FieldProtectionService protection
    ) {
        this.jdbc = jdbc;
        this.lookup = lookup;
        this.protection = protection;
    }

    @Transactional
    public long migrate() {

        jdbc.execute("""
                LOCK TABLE data_protection_migrations
                IN EXCLUSIVE MODE
                """);

        jdbc.execute("""
                LOCK TABLE users, students
                IN SHARE ROW EXCLUSIVE MODE
                """);

        long processed = migrateUsers();

        processed += migrateStudents();

        if (processed > 0) {

            jdbc.update("""
                    INSERT INTO data_protection_migrations (
                        id,
                        operation,
                        started_at,
                        completed_at,
                        processed_records,
                        key_version
                    )
                    VALUES (
                        ?,
                        'POPULATE_SENSITIVE_LOOKUPS',
                        CURRENT_TIMESTAMP,
                        CURRENT_TIMESTAMP,
                        ?,
                        ?
                    )
                    """,
                    UUID.randomUUID(),
                    processed,
                    protection.activeKeyVersion()
            );
        }

        return processed;
    }

    private long migrateUsers() {

        var rows = jdbc.queryForList("""
                SELECT id, email, email_lookup
                FROM users
                ORDER BY id
                """);

        long processed = 0;

        for (var row : rows) {

            UUID id = (UUID) row.get("id");

            String email = (String) row.get("email");

            byte[] current =
                    (byte[]) row.get("email_lookup");

            byte[] expected = lookup.emailIndex(email);

            if (current != null) {

                if (!MessageDigest.isEqual(
                        current,
                        expected
                )) {
                    throw new IllegalStateException(
                            "Invalid existing email lookup"
                    );
                }

                continue;
            }

            int updated = jdbc.update("""
                    UPDATE users
                    SET email_lookup = ?
                    WHERE id = ?
                      AND email_lookup IS NULL
                    """,
                    expected,
                    id
            );

            requireOne(updated);

            processed++;
        }

        return processed;
    }

    private long migrateStudents() {

        var rows = jdbc.queryForList("""
                SELECT
                    id,
                    institution_id,
                    enrollment_number,
                    enrollment_number_lookup
                FROM students
                ORDER BY id
                """);

        long processed = 0;

        for (var row : rows) {

            UUID id = (UUID) row.get("id");

            UUID institutionId =
                    (UUID) row.get("institution_id");

            String enrollment =
                    (String) row.get("enrollment_number");

            byte[] current =
                    (byte[]) row.get("enrollment_number_lookup");

            byte[] expected = lookup.enrollmentIndex(
                    institutionId,
                    enrollment
            );

            if (current != null) {

                if (!MessageDigest.isEqual(
                        current,
                        expected
                )) {
                    throw new IllegalStateException(
                            "Invalid existing enrollment lookup"
                    );
                }

                continue;
            }

            int updated = jdbc.update("""
                    UPDATE students
                    SET enrollment_number_lookup = ?
                    WHERE id = ?
                      AND enrollment_number_lookup IS NULL
                    """,
                    expected,
                    id
            );

            requireOne(updated);

            processed++;
        }

        return processed;
    }

    private void requireOne(int affectedRows) {

        if (affectedRows != 1) {
            throw new IllegalStateException("Unexpected lookup migration update count");
        }
    }
}