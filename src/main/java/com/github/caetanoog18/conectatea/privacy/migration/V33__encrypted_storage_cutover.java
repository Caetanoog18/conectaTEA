package com.github.caetanoog18.conectatea.privacy.migration;

import com.github.caetanoog18.conectatea.privacy.crypto.DataLookupService;
import com.github.caetanoog18.conectatea.privacy.protection.FieldProtectionService;
import com.github.caetanoog18.conectatea.privacy.verification.ProtectedStorageVerificationService;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.stereotype.Component;

import java.sql.Connection;

@Component
public class V33__encrypted_storage_cutover
        extends BaseJavaMigration {

    private final FieldProtectionService protection;

    private final DataLookupService lookup;

    private final boolean allowCutover;

    public V33__encrypted_storage_cutover(
            FieldProtectionService protection,
            DataLookupService lookup,

            @Value("${app.privacy.allow-cutover:false}")
            boolean allowCutover
    ) {
        this.protection = protection;
        this.lookup = lookup;
        this.allowCutover = allowCutover;
    }

    @Override
    public boolean canExecuteInTransaction() {
        return true;
    }

    @Override
    public void migrate(Context context) throws Exception {

        Connection connection = context.getConnection();

        if (connection.getAutoCommit()) {
            throw new IllegalStateException(
                    "Transactional migration required"
            );
        }

        JdbcTemplate jdbc = new JdbcTemplate(
                new SingleConnectionDataSource(
                        connection,
                        true
                )
        );

        jdbc.execute("""
                LOCK TABLE
                    users,
                    students,
                    guardians,
                    observations,
                    medical_documents,
                    student_portraits
                IN ACCESS EXCLUSIVE MODE
                """);

        Long total = jdbc.queryForObject("""
                SELECT
                    (SELECT COUNT(*) FROM users)
                    +
                    (SELECT COUNT(*) FROM students)
                    +
                    (SELECT COUNT(*) FROM guardians)
                    +
                    (SELECT COUNT(*) FROM observations)
                    +
                    (SELECT COUNT(*) FROM medical_documents)
                    +
                    (SELECT COUNT(*) FROM student_portraits)
                """,
                Long.class
        );

        if (total == null) {
            throw new IllegalStateException(
                    "Unable to determine migration size"
            );
        }

        if (total > 0) {

            String database = jdbc.queryForObject(
                    "SELECT current_database()",
                    String.class
            );

            if (!allowCutover
                    || !"conectatea_cutover".equals(database)) {

                throw new IllegalStateException(
                        "Cutover restricted to the verified database copy"
                );
            }

            var verification =
                    new ProtectedStorageVerificationService(
                            jdbc,
                            protection,
                            lookup
                    );

            long verified = verification.verify();

            if (verified != total) {

                throw new IllegalStateException(
                        "Protected record count mismatch"
                );
            }
        }

        addInstitutionScopes(jdbc);

        enforceEncryptedColumns(jdbc);

        removeOriginalColumns(jdbc);
    }

    private void addInstitutionScopes(
            JdbcTemplate jdbc
    ) {

        jdbc.execute("""
                ALTER TABLE observations
                ADD COLUMN institution_id UUID
                """);

        jdbc.execute("""
                UPDATE observations o
                SET institution_id = s.institution_id
                FROM students s
                WHERE s.id = o.student_id
                """);

        jdbc.execute("""
                ALTER TABLE observations
                ALTER COLUMN institution_id SET NOT NULL
                """);

        jdbc.execute("""
                ALTER TABLE observations
                ADD CONSTRAINT fk_observation_institution_student
                FOREIGN KEY (institution_id, student_id)
                REFERENCES students (institution_id, id)
                """);

        jdbc.execute("""
                ALTER TABLE medical_documents
                ADD COLUMN institution_id UUID
                """);

        jdbc.execute("""
                UPDATE medical_documents d
                SET institution_id = s.institution_id
                FROM students s
                WHERE s.id = d.student_id
                """);

        jdbc.execute("""
                ALTER TABLE medical_documents
                ALTER COLUMN institution_id SET NOT NULL
                """);

        jdbc.execute("""
                ALTER TABLE medical_documents
                ADD CONSTRAINT fk_document_institution_student
                FOREIGN KEY (institution_id, student_id)
                REFERENCES students (institution_id, id)
                """);
    }

    private void enforceEncryptedColumns(
            JdbcTemplate jdbc
    ) {

        jdbc.execute("""
                ALTER TABLE observations
                    ALTER COLUMN title_encrypted SET NOT NULL,
                    ALTER COLUMN content_encrypted SET NOT NULL
                """);

        jdbc.execute("""
                ALTER TABLE medical_documents
                    ALTER COLUMN title_encrypted SET NOT NULL,
                    ALTER COLUMN content_encrypted SET NOT NULL
                """);

        jdbc.execute("""
                ALTER TABLE medical_documents
                ADD CONSTRAINT ck_encrypted_document_size
                CHECK (
                    octet_length(content_encrypted)
                    = size_bytes + 33
                )
                """);

        jdbc.execute("""
                ALTER TABLE student_portraits
                    ALTER COLUMN photo_encrypted SET NOT NULL
                """);

        jdbc.execute("""
                ALTER TABLE users
                    ALTER COLUMN cpf_encrypted SET NOT NULL,
                    ALTER COLUMN cpf_lookup SET NOT NULL,
                    ALTER COLUMN full_name_encrypted SET NOT NULL,
                    ALTER COLUMN email_encrypted SET NOT NULL,
                    ALTER COLUMN email_lookup SET NOT NULL
                """);

        jdbc.execute("""
                ALTER TABLE students
                    ALTER COLUMN cpf_encrypted SET NOT NULL,
                    ALTER COLUMN cpf_lookup SET NOT NULL,
                    ALTER COLUMN full_name_encrypted SET NOT NULL,
                    ALTER COLUMN birth_date_encrypted SET NOT NULL,
                    ALTER COLUMN enrollment_number_encrypted SET NOT NULL,
                    ALTER COLUMN enrollment_number_lookup SET NOT NULL
                """);

        jdbc.execute("""
                ALTER TABLE guardians
                    ALTER COLUMN cpf_encrypted SET NOT NULL,
                    ALTER COLUMN cpf_lookup SET NOT NULL,
                    ALTER COLUMN full_name_encrypted SET NOT NULL,
                    ALTER COLUMN phone_encrypted SET NOT NULL
                """);
    }

    private void removeOriginalColumns(
            JdbcTemplate jdbc
    ) {

        jdbc.execute("""
                ALTER TABLE observations
                    DROP COLUMN title,
                    DROP COLUMN content
                """);

        jdbc.execute("""
                ALTER TABLE medical_documents
                    DROP COLUMN title,
                    DROP COLUMN content
                """);

        jdbc.execute("""
                ALTER TABLE student_portraits
                    DROP COLUMN photo
                """);

        jdbc.execute("""
                ALTER TABLE users
                    DROP COLUMN cpf,
                    DROP COLUMN full_name,
                    DROP COLUMN email
                """);

        jdbc.execute("""
                ALTER TABLE students
                    DROP COLUMN cpf,
                    DROP COLUMN full_name,
                    DROP COLUMN preferred_name,
                    DROP COLUMN birth_date,
                    DROP COLUMN enrollment_number
                """);

        jdbc.execute("""
                ALTER TABLE guardians
                    DROP COLUMN cpf,
                    DROP COLUMN full_name,
                    DROP COLUMN email,
                    DROP COLUMN phone
                """);
    }
}