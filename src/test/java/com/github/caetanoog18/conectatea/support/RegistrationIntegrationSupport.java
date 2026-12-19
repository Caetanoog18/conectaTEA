package com.github.caetanoog18.conectatea.support;

import org.springframework.test.context.jdbc.Sql;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

@Sql("/school.sql")
public abstract class RegistrationIntegrationSupport {
    @org.springframework.beans.factory.annotation.Autowired
    private com.github.caetanoog18.conectatea.support.CryptoFixtures fx;

    @Autowired
    private JdbcTemplate database;

    @BeforeEach
    protected void prepareRegistrationAccess() {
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
        fx.user(role, role + "@example.org", "test-hash", role);
    }

    protected UUID insertStudentInSecondSchool() {
        UUID institutionId = insertSchool("Secondary");
        UUID studentId = UUID.randomUUID();

        studentId = fx.insertStudent(institutionId, "OTHER");

        return studentId;
    }
}