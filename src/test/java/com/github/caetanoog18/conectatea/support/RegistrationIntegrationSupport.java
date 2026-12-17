package com.github.caetanoog18.conectatea.support;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

public abstract class RegistrationIntegrationSupport {
    @Autowired
    private JdbcTemplate database;

    @BeforeEach
    protected void prepareRegistrationAccess() {
        insertSchool("Primary");
        insertAccount("ADMINISTRATOR");
        insertAccount("PEDAGOGICAL_COORDINATOR");
        insertAccount("TEACHER");
    }

    private UUID insertSchool(String name) {
        UUID id = UUID.randomUUID();

        database.update("""
                INSERT INTO institutions (id, name, email, city, state)
                VALUES (?, ?, ?, 'Blumenau', 'SC')
                """, id, name, name + "@example.org");

        return id;
    }

    private void insertAccount(String role) {
        database.update("""
                INSERT INTO users (id, full_name, email, password_hash, role, cpf)
                VALUES (?, ?, ?, 'test-hash', ?, ?)
                """, UUID.randomUUID(), role, role + "@example.org", role, TestCpf.next());
    }

    protected UUID insertStudentInSecondSchool() {
        database.execute("ALTER TABLE institutions DROP CONSTRAINT uk_institutions_singleton");
        UUID institutionId = insertSchool("Secondary");
        UUID studentId = UUID.randomUUID();

        database.update("""
                INSERT INTO students (
                    id, institution_id, full_name, birth_date,
                    enrollment_number, school_year, grade_level, cpf
                )
                VALUES (?, ?, 'Other student', DATE '2015-01-01', 'OTHER', 2026, '5', ?)
                """, studentId, institutionId, TestCpf.next());

        return studentId;
    }
}