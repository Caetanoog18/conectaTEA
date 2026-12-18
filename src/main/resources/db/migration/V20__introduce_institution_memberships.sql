CREATE TABLE institution_memberships (
                                         institution_id UUID NOT NULL REFERENCES institutions (id),
                                         user_id UUID NOT NULL REFERENCES users (id),
                                         role VARCHAR(40) NOT NULL,
                                         active BOOLEAN NOT NULL DEFAULT TRUE,
                                         created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                         updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                         PRIMARY KEY (institution_id, user_id),

                                         CONSTRAINT ck_institution_memberships_role CHECK (
                                             role IN (
                                                      'ADMINISTRATOR',
                                                      'PEDAGOGICAL_COORDINATOR',
                                                      'TEACHER',
                                                      'AEE_TEACHER',
                                                      'PSYCHOLOGIST',
                                                      'PHYSICIAN',
                                                      'LEGAL_GUARDIAN'
                                                 )
                                             )
);

CREATE INDEX idx_memberships_user
    ON institution_memberships (user_id, institution_id);

ALTER TABLE students
    ADD COLUMN institution_id UUID REFERENCES institutions (id);

ALTER TABLE guardians
    ADD COLUMN institution_id UUID REFERENCES institutions (id);

CREATE INDEX idx_students_institution_name
    ON students (institution_id, full_name, id);

CREATE INDEX idx_guardians_institution_name
    ON guardians (institution_id, full_name, id);

INSERT INTO institution_memberships (institution_id, user_id, role, active)
SELECT i.id, u.id, u.role, u.active
FROM institutions i
         CROSS JOIN users u;

UPDATE students
SET institution_id = (SELECT id FROM institutions)
WHERE EXISTS (SELECT 1 FROM institutions);

UPDATE guardians
SET institution_id = (SELECT id FROM institutions)
WHERE EXISTS (SELECT 1 FROM institutions);