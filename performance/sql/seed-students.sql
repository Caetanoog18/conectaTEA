\set ON_ERROR_STOP on

BEGIN;

DO $$
BEGIN
    IF (
SELECT COUNT(*)
FROM institutions
WHERE email = 'performance-school@example.org'
    ) <> 1 THEN
        RAISE EXCEPTION 'Performance institution not found or ambiguous';
END IF;
END;
$$;

CREATE OR REPLACE FUNCTION pg_temp.cpf_digit(value TEXT)
RETURNS INTEGER
LANGUAGE plpgsql
IMMUTABLE
AS $$
DECLARE
total INTEGER := 0;
    result INTEGER;
position INTEGER;
BEGIN
FOR position IN 1..length(value) LOOP
        total := total
            + substring(value FROM position FOR 1)::INTEGER
            * (length(value) + 2 - position);
END LOOP;

    result := (total * 10) % 11;

    IF result = 10 THEN
        RETURN 0;
END IF;

RETURN result;
END;
$$;

CREATE OR REPLACE FUNCTION pg_temp.synthetic_cpf(sequence_number INTEGER)
RETURNS TEXT
LANGUAGE plpgsql
IMMUTABLE
AS $$
DECLARE
base TEXT;
    first_digit INTEGER;
    second_digit INTEGER;
BEGIN
    base := lpad((700000000 + sequence_number)::TEXT, 9, '0');

    first_digit := pg_temp.cpf_digit(base);

    second_digit := pg_temp.cpf_digit(
        base || first_digit::TEXT
    );

RETURN base || first_digit::TEXT || second_digit::TEXT;
END;
$$;

INSERT INTO students (
    id,
    institution_id,
    full_name,
    preferred_name,
    birth_date,
    enrollment_number,
    school_year,
    grade_level,
    class_name,
    cpf,
    active
)
SELECT
    gen_random_uuid(),
    institution.id,
    'Performance Student ' || lpad(sequence_number::TEXT, 6, '0'),
    'Student ' || sequence_number,
    DATE '2010-01-01' + (sequence_number % 3650),
    'PERF-' || lpad(sequence_number::TEXT, 6, '0'),
    2026,
    ((sequence_number % 9) + 1)::TEXT || 'º ano',
    'Turma ' || chr(65 + sequence_number % 5),
    pg_temp.synthetic_cpf(sequence_number),
    TRUE
FROM generate_series(1, 10000) AS series(sequence_number)
         CROSS JOIN institutions institution
WHERE institution.email = 'performance-school@example.org'
    ON CONFLICT DO NOTHING;

ANALYZE students;

COMMIT;

SELECT
    institution.name,
    COUNT(*) AS total_students
FROM students student
         JOIN institutions institution
              ON institution.id = student.institution_id
WHERE institution.email = 'performance-school@example.org'
GROUP BY institution.name;