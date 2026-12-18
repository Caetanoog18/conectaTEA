DROP INDEX uk_students_enrollment_number_lower;
DROP INDEX uk_students_cpf;
DROP INDEX uk_guardians_cpf;
ALTER TABLE guardians DROP CONSTRAINT uk_guardians_user;

CREATE UNIQUE INDEX uk_students_enrollment_number_lower
    ON students (institution_id, LOWER(enrollment_number)) NULLS NOT DISTINCT;

CREATE UNIQUE INDEX uk_students_cpf
    ON students (institution_id, cpf) NULLS NOT DISTINCT;

CREATE UNIQUE INDEX uk_guardians_cpf
    ON guardians (institution_id, cpf) NULLS NOT DISTINCT;

CREATE UNIQUE INDEX uk_guardians_user
    ON guardians (institution_id, user_id) NULLS NOT DISTINCT
    WHERE user_id IS NOT NULL;

CREATE FUNCTION provision_single_school_memberships()
    RETURNS TRIGGER
    LANGUAGE plpgsql
AS $$
BEGIN
    IF TG_TABLE_NAME = 'institutions' THEN
        IF NOT EXISTS (SELECT 1 FROM institutions WHERE id <> NEW.id) THEN
            INSERT INTO institution_memberships (institution_id, user_id, role, active)
SELECT NEW.id, id, role, active FROM users
    ON CONFLICT (institution_id, user_id) DO NOTHING;
END IF;
ELSE
        INSERT INTO institution_memberships (institution_id, user_id, role, active)
SELECT id, NEW.id, NEW.role, NEW.active
FROM institutions
WHERE (SELECT COUNT(*) FROM institutions) = 1;
END IF;

RETURN NEW;
END;
$$;

CREATE TRIGGER provision_first_school_memberships
    AFTER INSERT ON institutions
    FOR EACH ROW EXECUTE FUNCTION provision_single_school_memberships();

CREATE TRIGGER provision_single_school_user
    AFTER INSERT ON users
    FOR EACH ROW EXECUTE FUNCTION provision_single_school_memberships();