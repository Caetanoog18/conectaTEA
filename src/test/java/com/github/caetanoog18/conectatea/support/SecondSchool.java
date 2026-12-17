package com.github.caetanoog18.conectatea.support;

import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

public final class SecondSchool {
    private SecondSchool() {
    }

    public static UUID create(JdbcTemplate database) {
        UUID id = UUID.randomUUID();
        database.execute("ALTER TABLE institutions DROP CONSTRAINT uk_institutions_singleton");
        database.update("""
                INSERT INTO institutions (id, name, email, city, state)
                VALUES (?, 'Secondary school', 'secondary@example.org', 'Blumenau', 'SC')
                """, id);
        return id;
    }

    public static UUID addMember(JdbcTemplate database, UUID userId) {
        UUID id = create(database);
        database.update("""
                INSERT INTO institution_memberships (institution_id, user_id, role)
                SELECT ?, id, role FROM users WHERE id = ?
                """, id, userId);
        return id;
    }
}