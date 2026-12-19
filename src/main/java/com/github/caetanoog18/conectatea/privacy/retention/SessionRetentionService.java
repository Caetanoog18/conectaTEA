package com.github.caetanoog18.conectatea.privacy.retention;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class SessionRetentionService {
    private final JdbcTemplate jdbc;
    private final Clock clock;
    private final int retentionDays;

    public SessionRetentionService(
            JdbcTemplate jdbc,
            Clock clock,
            @Value("${app.privacy.retention.session-days:30}")
            int retentionDays
    ) {
        if (retentionDays < 1 || retentionDays > 3650) {
            throw new IllegalArgumentException("Invalid session retention period");
        }

        this.jdbc = jdbc;
        this.clock = clock;
        this.retentionDays = retentionDays;
    }

    public long countExpiredSessions() {

        Long count = jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM browser_sessions
                WHERE expires_at < ?
                """,
                Long.class,
                cutoff()
        );

        return count == null ? 0 : count;
    }

    @Transactional
    public int purgeExpiredSessions() {

        return jdbc.update("""
                DELETE FROM browser_sessions
                WHERE id IN (
                    SELECT id
                    FROM browser_sessions
                    WHERE expires_at < ?
                    ORDER BY expires_at, id
                    LIMIT 1000
                    FOR UPDATE SKIP LOCKED
                )
                """,
                cutoff()
        );
    }

    private Timestamp cutoff() {
        Instant limit = clock.instant().minus(retentionDays, ChronoUnit.DAYS);

        return Timestamp.from(limit);
    }
}