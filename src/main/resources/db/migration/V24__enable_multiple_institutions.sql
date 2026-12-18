DROP TRIGGER provision_first_school_memberships ON institutions;
DROP TRIGGER provision_single_school_user ON users;
DROP FUNCTION provision_single_school_memberships();
DROP TRIGGER initialize_first_institution ON institutions;
DROP TRIGGER assign_student_institution ON students;
DROP TRIGGER assign_guardian_institution ON guardians;
DROP TRIGGER assign_link_institution ON student_guardians;
DROP FUNCTION initialize_first_institution();
DROP FUNCTION assign_single_institution();
DROP FUNCTION assign_missing_institutions(UUID);

ALTER TABLE students ALTER COLUMN institution_id SET NOT NULL;
ALTER TABLE guardians ALTER COLUMN institution_id SET NOT NULL;
ALTER TABLE student_guardians ALTER COLUMN institution_id SET NOT NULL;
ALTER TABLE institutions DROP COLUMN singleton_marker;