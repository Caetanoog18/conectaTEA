ALTER TABLE student_portraits
    ADD CONSTRAINT fk_student_portraits_institution_student
        FOREIGN KEY (institution_id, student_id)
        REFERENCES students (institution_id, id)
        ON DELETE CASCADE;