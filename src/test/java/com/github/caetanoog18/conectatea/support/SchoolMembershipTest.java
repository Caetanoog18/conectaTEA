package com.github.caetanoog18.conectatea.support;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

public abstract class SchoolMembershipTest {
    @Autowired
    private JdbcTemplate database;

    protected void disableMembership(UUID userId) {
        int updated = database.update("""
                UPDATE institution_memberships
                SET active = false
                WHERE user_id = ? AND active = true
                """, userId);

        assertThat(updated).isOne();
    }
}