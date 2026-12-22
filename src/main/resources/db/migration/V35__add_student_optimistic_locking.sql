ALTER TABLE students
    ADD COLUMN row_version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE students
    ADD CONSTRAINT ck_students_row_version
        CHECK (row_version >= 0);