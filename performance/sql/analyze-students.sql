\set ON_ERROR_STOP on

SELECT id AS institution_id
FROM institutions
WHERE email = 'performance-school@example.org'
    \gset

    \echo 'First page ordered by name'

EXPLAIN (ANALYZE, BUFFERS, SETTINGS)
SELECT *
FROM students
WHERE institution_id = :'institution_id'::UUID
ORDER BY full_name
    LIMIT 20 OFFSET 0;

\echo 'First page ordered by name and identifier'

EXPLAIN (ANALYZE, BUFFERS, SETTINGS)
SELECT *
FROM students
WHERE institution_id = :'institution_id'::UUID
ORDER BY full_name, id
    LIMIT 20 OFFSET 0;

\echo 'Deep pagination'

EXPLAIN (ANALYZE, BUFFERS, SETTINGS)
SELECT *
FROM students
WHERE institution_id = :'institution_id'::UUID
ORDER BY full_name, id
    LIMIT 20 OFFSET 8000;

\echo 'Student count'

EXPLAIN (ANALYZE, BUFFERS, SETTINGS)
SELECT COUNT(*)
FROM students
WHERE institution_id = :'institution_id'::UUID;

\echo 'Enrollment lookup using upper'

EXPLAIN (ANALYZE, BUFFERS, SETTINGS)
SELECT EXISTS (
    SELECT 1
    FROM students
    WHERE institution_id = :'institution_id'::UUID
        AND UPPER(enrollment_number) = UPPER('PERF-009999')
);

\echo 'Enrollment lookup using lower'

EXPLAIN (ANALYZE, BUFFERS, SETTINGS)
SELECT EXISTS (
    SELECT 1
    FROM students
    WHERE institution_id = :'institution_id'::UUID
        AND LOWER(enrollment_number) = LOWER('PERF-009999')
);