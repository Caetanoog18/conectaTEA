CREATE TABLE student_portraits (
    institution_id UUID NOT NULL REFERENCES institutions(id) ON DELETE CASCADE,
    student_id UUID NOT NULL REFERENCES students(id) ON DELETE CASCADE,
    photo BYTEA NOT NULL,
    PRIMARY KEY (institution_id, student_id)
);