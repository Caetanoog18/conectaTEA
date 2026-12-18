ALTER TABLE institutions
    ADD COLUMN student_count_version UUID DEFAULT gen_random_uuid() NOT NULL;

CREATE OR REPLACE FUNCTION refresh_student_count_version()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
UPDATE institutions
SET student_count_version = gen_random_uuid()
WHERE id = OLD.institution_id;

RETURN OLD;
END IF;

    IF TG_OP = 'UPDATE' THEN
        IF OLD.institution_id IS NOT DISTINCT FROM NEW.institution_id THEN
            RETURN NEW;
END IF;

UPDATE institutions
SET student_count_version = gen_random_uuid()
WHERE id IN (OLD.institution_id, NEW.institution_id);

RETURN NEW;
END IF;

UPDATE institutions
SET student_count_version = gen_random_uuid()
WHERE id = NEW.institution_id;

RETURN NEW;
END;
$$;

CREATE TRIGGER trg_student_count_version
    AFTER INSERT OR DELETE OR UPDATE OF institution_id
ON students
FOR EACH ROW
EXECUTE FUNCTION refresh_student_count_version();