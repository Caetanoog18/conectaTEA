INSERT INTO institutions (id, name, email, city, state)
VALUES (gen_random_uuid(), 'Primary school', 'primary@example.org', 'Blumenau', 'SC')
    ON CONFLICT (singleton_marker) DO NOTHING;