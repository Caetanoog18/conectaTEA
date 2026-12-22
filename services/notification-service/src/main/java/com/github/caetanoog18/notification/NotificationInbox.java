package com.github.caetanoog18.notification;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Repository
public class NotificationInbox {
    private final JdbcTemplate database;

    public NotificationInbox(JdbcTemplate database) {
        this.database = database;
    }

    public record Job(UUID eventId, UUID owner, int attempts) { }

    public record Result(
            UUID eventId,
            String status,
            int attempts,
            String error
    ) {
    }

    @Transactional
    public boolean receive(UUID eventId) {
        return database.update("""
                INSERT INTO notification_inbox (
                    event_id,
                    event_version,
                    event_type
                )
                VALUES (?, 1, 'INVITATION')
                ON CONFLICT (event_id) DO NOTHING
                """, eventId) == 1;
    }

    @Transactional
    public Optional<Job> claim() {
        UUID owner = UUID.randomUUID();

        return database.query("""
                WITH candidate AS (
                    SELECT event_id
                    FROM notification_inbox
                    WHERE (
                        status = 'PENDING'
                        AND next_attempt_at <= CURRENT_TIMESTAMP
                    )
                    OR (
                        status = 'PROCESSING'
                        AND processing_until <= CURRENT_TIMESTAMP
                    )
                    ORDER BY received_at
                    FOR UPDATE SKIP LOCKED
                    LIMIT 1
                )
                UPDATE notification_inbox n
                SET status = 'PROCESSING',
                    processing_owner = ?,
                    processing_until = CURRENT_TIMESTAMP
                        + INTERVAL '120 seconds',
                    next_attempt_at = NULL,
                    updated_at = CURRENT_TIMESTAMP
                FROM candidate
                WHERE n.event_id = candidate.event_id
                RETURNING n.event_id,
                          n.processing_owner,
                          n.attempts
                """,
                (rs, row) -> new Job(
                        rs.getObject("event_id", UUID.class),
                        rs.getObject("processing_owner", UUID.class),
                        rs.getInt("attempts")
                ),
                owner
        ).stream().findFirst();
    }

    @Transactional
    public boolean owns(Job job) {
        Boolean result = database.queryForObject("""
                SELECT EXISTS (
                    SELECT 1
                    FROM notification_inbox
                    WHERE event_id = ?
                      AND status = 'PROCESSING'
                      AND processing_owner = ?
                      AND processing_until > CURRENT_TIMESTAMP
                )
                """,
                Boolean.class,
                job.eventId(),
                job.owner()
        );

        return Boolean.TRUE.equals(result);
    }

    @Transactional
    public boolean retry(
            Job job,
            String reason,
            int delaySeconds
    ) {
        return database.update("""
                UPDATE notification_inbox
                SET status = 'PENDING',
                    attempts = attempts + 1,
                    next_attempt_at = CURRENT_TIMESTAMP
                        + (? * INTERVAL '1 second'),
                    processing_owner = NULL,
                    processing_until = NULL,
                    last_error = ?,
                    updated_at = clock_timestamp()
                WHERE event_id = ?
                  AND status = 'PROCESSING'
                  AND processing_owner = ?
                """,
                delaySeconds,
                reason,
                job.eventId(),
                job.owner()
        ) == 1;
    }

    @Transactional
    public boolean defer(Job job, String reason) {
        return database.update("""
                UPDATE notification_inbox
                SET status = 'PENDING',
                    next_attempt_at = CURRENT_TIMESTAMP
                        + INTERVAL '10 seconds',
                    processing_owner = NULL,
                    processing_until = NULL,
                    last_error = ?,
                    updated_at = clock_timestamp()
                WHERE event_id = ?
                  AND status = 'PROCESSING'
                  AND processing_owner = ?
                """,
                reason,
                job.eventId(),
                job.owner()
        ) == 1;
    }

    @Transactional
    public boolean complete(
            Job job,
            String status,
            String reason
    ) {
        if (!"SENT".equals(status)
                && !"DEAD".equals(status)
                && !"CANCELLED".equals(status)) {
            throw new IllegalArgumentException("Invalid final status");
        }

        int increment = "CANCELLED".equals(status) ? 0 : 1;

        return database.update("""
                UPDATE notification_inbox
                SET status = ?,
                    attempts = attempts + ?,
                    next_attempt_at = NULL,
                    processing_owner = NULL,
                    processing_until = NULL,
                    last_error = ?,
                    completed_at = clock_timestamp(),
                    updated_at = clock_timestamp(),
                    report_after = clock_timestamp()
                WHERE event_id = ?
                  AND status = 'PROCESSING'
                  AND processing_owner = ?
                """,
                status,
                increment,
                reason,
                job.eventId(),
                job.owner()
        ) == 1;
    }

    @Transactional
    public Optional<Result> claimResult() {
        return database.query("""
                WITH candidate AS (
                    SELECT event_id
                    FROM notification_inbox
                    WHERE status IN ('SENT', 'DEAD', 'CANCELLED')
                      AND reported_at IS NULL
                      AND report_after <= CURRENT_TIMESTAMP
                    ORDER BY report_after, completed_at
                    FOR UPDATE SKIP LOCKED
                    LIMIT 1
                )
                UPDATE notification_inbox n
                SET report_after = CURRENT_TIMESTAMP
                        + INTERVAL '30 seconds',
                    report_attempts = report_attempts + 1
                FROM candidate
                WHERE n.event_id = candidate.event_id
                RETURNING n.event_id,
                          n.status,
                          n.attempts,
                          n.last_error
                """,
                (rs, row) -> new Result(
                        rs.getObject("event_id", UUID.class),
                        rs.getString("status"),
                        rs.getInt("attempts"),
                        rs.getString("last_error")
                )
        ).stream().findFirst();
    }

    @Transactional
    public void reported(UUID eventId) {
        database.update("""
                UPDATE notification_inbox
                SET reported_at = clock_timestamp(),
                    updated_at = clock_timestamp()
                WHERE event_id = ?
                  AND reported_at IS NULL
                  AND status IN ('SENT', 'DEAD', 'CANCELLED')
                """, eventId);
    }
}