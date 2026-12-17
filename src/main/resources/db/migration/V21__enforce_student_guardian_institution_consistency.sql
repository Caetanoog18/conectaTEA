ALTER TABLE student_guardians
    ADD COLUMN institution_id UUID;

ALTER TABLE students
    ADD CONSTRAINT uk_students_institution_id
        UNIQUE (institution_id, id);

ALTER TABLE guardians
    ADD CONSTRAINT uk_guardians_institution_id
        UNIQUE (institution_id, id);

ALTER TABLE student_guardians
    ADD CONSTRAINT fk_link_student_institution
        FOREIGN KEY (institution_id, student_id)
            REFERENCES students (institution_id, id),
    ADD CONSTRAINT fk_link_guardian_institution
        FOREIGN KEY (institution_id, guardian_id)
        REFERENCES guardians (institution_id, id);

CREATE FUNCTION assign_missing_institutions(school_id UUID)
    RETURNS VOID
    LANGUAGE plpgsql
AS $$
BEGIN
UPDATE students
SET institution_id = school_id
WHERE institution_id IS NULL;

UPDATE guardians
SET institution_id = school_id
WHERE institution_id IS NULL;

UPDATE student_guardians
SET institution_id = school_id
WHERE institution_id IS NULL;
END;
$$;

SELECT assign_missing_institutions(id)
FROM institutions;

CREATE FUNCTION initialize_first_institution()
    RETURNS TRIGGER
    LANGUAGE plpgsql
AS $$
BEGIN
    PERFORM assign_missing_institutions(NEW.id);

RETURN NEW;
END;
$$;

CREATE TRIGGER initialize_first_institution
    AFTER INSERT ON institutions
    FOR EACH ROW
    EXECUTE FUNCTION initialize_first_institution();

CREATE FUNCTION assign_single_institution()
    RETURNS TRIGGER
    LANGUAGE plpgsql
AS $$
BEGIN
    IF NEW.institution_id IS NULL THEN
        NEW.institution_id := (
            SELECT id
            FROM institutions
        );
END IF;

RETURN NEW;
END;
$$;

CREATE TRIGGER assign_student_institution
    BEFORE INSERT OR UPDATE ON students
                         FOR EACH ROW
                         EXECUTE FUNCTION assign_single_institution();

CREATE TRIGGER assign_guardian_institution
    BEFORE INSERT OR UPDATE ON guardians
                         FOR EACH ROW
                         EXECUTE FUNCTION assign_single_institution();

CREATE TRIGGER assign_link_institution
    BEFORE INSERT OR UPDATE ON student_guardians
                         FOR EACH ROW
                         EXECUTE FUNCTION assign_single_institution();