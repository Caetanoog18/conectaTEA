ALTER TABLE observations
    ADD COLUMN title_encrypted BYTEA,
    ADD COLUMN content_encrypted BYTEA;

ALTER TABLE medical_documents
    ADD COLUMN title_encrypted BYTEA,
    ADD COLUMN content_encrypted BYTEA;

ALTER TABLE student_portraits
    ADD COLUMN photo_encrypted BYTEA;

ALTER TABLE students
    ADD COLUMN cpf_encrypted BYTEA,
    ADD COLUMN cpf_lookup BYTEA,
    ADD COLUMN full_name_encrypted BYTEA,
    ADD COLUMN preferred_name_encrypted BYTEA,
    ADD COLUMN birth_date_encrypted BYTEA,
    ADD COLUMN enrollment_number_encrypted BYTEA;

ALTER TABLE guardians
    ADD COLUMN cpf_encrypted BYTEA,
    ADD COLUMN cpf_lookup BYTEA,
    ADD COLUMN full_name_encrypted BYTEA,
    ADD COLUMN email_encrypted BYTEA,
    ADD COLUMN phone_encrypted BYTEA;

ALTER TABLE users
    ADD COLUMN cpf_encrypted BYTEA,
    ADD COLUMN cpf_lookup BYTEA,
    ADD COLUMN full_name_encrypted BYTEA,
    ADD COLUMN email_encrypted BYTEA;

CREATE UNIQUE INDEX uk_students_cpf_lookup
    ON students (institution_id, cpf_lookup)
    WHERE cpf_lookup IS NOT NULL;

CREATE UNIQUE INDEX uk_guardians_cpf_lookup
    ON guardians (institution_id, cpf_lookup)
    WHERE cpf_lookup IS NOT NULL;

CREATE UNIQUE INDEX uk_users_cpf_lookup
    ON users (cpf_lookup)
    WHERE cpf_lookup IS NOT NULL;

ALTER TABLE students
    ADD CONSTRAINT ck_students_cpf_lookup_length
        CHECK (
            cpf_lookup IS NULL
                OR octet_length(cpf_lookup) = 32
            );

ALTER TABLE guardians
    ADD CONSTRAINT ck_guardians_cpf_lookup_length
        CHECK (
            cpf_lookup IS NULL
                OR octet_length(cpf_lookup) = 32
            );

ALTER TABLE users
    ADD CONSTRAINT ck_users_cpf_lookup_length
        CHECK (
            cpf_lookup IS NULL
                OR octet_length(cpf_lookup) = 32
            );

ALTER TABLE observations
    ADD CONSTRAINT ck_observations_encrypted_pair
        CHECK (
            (title_encrypted IS NULL)
                =
            (content_encrypted IS NULL)
            );

ALTER TABLE medical_documents
    ADD CONSTRAINT ck_medical_documents_encrypted_pair
        CHECK (
            (title_encrypted IS NULL)
                =
            (content_encrypted IS NULL)
            );

CREATE TABLE data_protection_migrations
(
    id UUID PRIMARY KEY,

    operation VARCHAR(60) NOT NULL,

    started_at TIMESTAMPTZ NOT NULL,

    completed_at TIMESTAMPTZ,

    processed_records BIGINT NOT NULL DEFAULT 0,

    key_version INTEGER NOT NULL,

    CONSTRAINT ck_protection_processed_records
        CHECK (processed_records >= 0),

    CONSTRAINT ck_protection_key_version
        CHECK (key_version > 0)
);