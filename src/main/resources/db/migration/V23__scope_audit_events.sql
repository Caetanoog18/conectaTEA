ALTER TABLE audit_events ADD COLUMN institution_id UUID;

UPDATE audit_events AS event
SET institution_id = student.institution_id
    FROM students AS student
WHERE event.student_id = student.id;

UPDATE audit_events
SET institution_id = (SELECT id FROM institutions)
WHERE institution_id IS NULL
  AND (SELECT COUNT(*) FROM institutions) = 1;

CREATE INDEX idx_audit_events_institution_date
    ON audit_events (institution_id, occurred_at DESC, id DESC);