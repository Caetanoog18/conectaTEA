INSERT INTO institutions (id, name, email, city, state)
SELECT gen_random_uuid(), 'Primary school', 'primary@example.org', 'Blumenau', 'SC'
    WHERE NOT EXISTS (SELECT 1 FROM institutions);

CREATE OR REPLACE FUNCTION fixture_assign_school() RETURNS trigger LANGUAGE plpgsql AS '
BEGIN
    IF NEW.institution_id IS NULL THEN
        NEW.institution_id := (SELECT id FROM institutions);
    END IF;
    RETURN NEW;
END;
';

CREATE OR REPLACE TRIGGER fixture_student BEFORE INSERT ON students
FOR EACH ROW EXECUTE FUNCTION fixture_assign_school();

CREATE OR REPLACE TRIGGER fixture_guardian BEFORE INSERT ON guardians
FOR EACH ROW EXECUTE FUNCTION fixture_assign_school();

CREATE OR REPLACE TRIGGER fixture_link BEFORE INSERT ON student_guardians
FOR EACH ROW EXECUTE FUNCTION fixture_assign_school();

CREATE OR REPLACE FUNCTION fixture_membership() RETURNS trigger LANGUAGE plpgsql AS '
BEGIN
    INSERT INTO institution_memberships (institution_id, user_id, role, active)
    SELECT id, NEW.id, NEW.role, NEW.active FROM institutions
    WHERE (SELECT count(*) FROM institutions) = 1
    ON CONFLICT DO NOTHING;
    RETURN NEW;
END;
';

CREATE OR REPLACE TRIGGER fixture_account AFTER INSERT ON users
FOR EACH ROW EXECUTE FUNCTION fixture_membership();