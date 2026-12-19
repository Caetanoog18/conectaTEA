ALTER TABLE users
    ADD COLUMN email_lookup BYTEA;

ALTER TABLE students
    ADD COLUMN enrollment_number_lookup BYTEA;

CREATE UNIQUE INDEX uk_users_email_lookup
    ON users (email_lookup)
    WHERE email_lookup IS NOT NULL;

CREATE UNIQUE INDEX uk_students_enrollment_lookup
    ON students (
                 institution_id,
                 enrollment_number_lookup
        )
    WHERE enrollment_number_lookup IS NOT NULL;

ALTER TABLE users
    ADD CONSTRAINT ck_users_email_lookup_length
        CHECK (
            email_lookup IS NULL
                OR octet_length(email_lookup) = 32
            );

ALTER TABLE students
    ADD CONSTRAINT ck_students_enrollment_lookup_length
        CHECK (
            enrollment_number_lookup IS NULL
                OR octet_length(enrollment_number_lookup) = 32
            );