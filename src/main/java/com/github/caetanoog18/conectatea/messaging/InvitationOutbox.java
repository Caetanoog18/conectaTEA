package com.github.caetanoog18.conectatea.messaging;

import com.github.caetanoog18.conectatea.identity.invitation.Invitation;
import com.github.caetanoog18.conectatea.privacy.crypto.DataEncryptionService;
import com.github.caetanoog18.conectatea.privacy.crypto.EncryptionContext;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Service
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true")
public class InvitationOutbox {
    private final JdbcTemplate database;
    private final DataEncryptionService encryption;

    public InvitationOutbox(JdbcTemplate database, DataEncryptionService encryption) {
        this.database = database;
        this.encryption = encryption;
    }

    public record Publication(UUID id, String status) {
    }

    public record Pending(
            UUID id,
            UUID invitationId,
            UUID institutionId,
            byte[] encryptedToken,
            int attempts
    ) {
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(Invitation invitation, String token) {
        UUID eventId = UUID.randomUUID();

        byte[] protectedToken = encryption.encrypt(
                token,
                context(invitation.institutionId(), eventId)
        );

        database.update("""
                INSERT INTO invitation_outbox (
                    id,
                    invitation_id,
                    institution_id,
                    token_encrypted
                )
                VALUES (?, ?, ?, ?)
                """,
                eventId,
                invitation.id(),
                invitation.institutionId(),
                protectedToken
        );
    }

    @Transactional
    public Optional<Publication> claim() {
        return database.query("""
                WITH candidate AS (
                    SELECT id
                    FROM invitation_outbox
                    WHERE status IN ('PENDING', 'DEAD_PENDING')
                      AND next_attempt_at <= CURRENT_TIMESTAMP
                      AND publish_after <= CURRENT_TIMESTAMP
                    ORDER BY publish_after, created_at
                    FOR UPDATE SKIP LOCKED
                    LIMIT 1
                )
                UPDATE invitation_outbox o
                SET publish_after = CURRENT_TIMESTAMP + INTERVAL '60 seconds',
                    publish_attempts = publish_attempts + 1,
                    updated_at = CURRENT_TIMESTAMP
                FROM candidate
                WHERE o.id = candidate.id
                RETURNING o.id, o.status
                """,
                (rs, row) -> new Publication(
                        rs.getObject("id", UUID.class),
                        rs.getString("status")
                )
        ).stream().findFirst();
    }

    @Transactional
    public void confirmed(Publication publication) {
        if ("DEAD_PENDING".equals(publication.status())) {
            database.update("""
                    UPDATE invitation_outbox
                    SET status = 'DEAD',
                        published_at = CURRENT_TIMESTAMP,
                        completed_at = CURRENT_TIMESTAMP,
                        updated_at = CURRENT_TIMESTAMP
                    WHERE id = ?
                      AND status = 'DEAD_PENDING'
                    """, publication.id());

            return;
        }

        database.update("""
                UPDATE invitation_outbox
                SET published_at = CURRENT_TIMESTAMP,
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                  AND status = 'PENDING'
                """, publication.id());
    }

    @Transactional
    public void publicationFailed(Publication publication) {
        database.update("""
                UPDATE invitation_outbox
                SET publish_after = CURRENT_TIMESTAMP + INTERVAL '10 seconds',
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = ?
                  AND status = ?
                """, publication.id(), publication.status());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Pending> lockPending(UUID eventId) {
        return database.query("""
                SELECT id, invitation_id, institution_id,
                       token_encrypted, attempts
                FROM invitation_outbox
                WHERE id = ?
                  AND status = 'PENDING'
                  AND next_attempt_at <= CURRENT_TIMESTAMP
                FOR UPDATE
                """,
                (rs, row) -> new Pending(
                        rs.getObject("id", UUID.class),
                        rs.getObject("invitation_id", UUID.class),
                        rs.getObject("institution_id", UUID.class),
                        rs.getBytes("token_encrypted"),
                        rs.getInt("attempts")
                ),
                eventId
        ).stream().findFirst();
    }

    public String decrypt(Pending pending) {
        return encryption.decrypt(
                pending.encryptedToken(),
                context(pending.institutionId(), pending.id())
        );
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void sent(UUID eventId) {
        database.update("""
                UPDATE invitation_outbox
                SET status = 'SENT',
                    attempts = attempts + 1,
                    token_encrypted = NULL,
                    completed_at = CURRENT_TIMESTAMP,
                    updated_at = CURRENT_TIMESTAMP,
                    last_error = NULL
                WHERE id = ?
                  AND status = 'PENDING'
                """, eventId);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void cancel(UUID eventId) {
        database.update("""
                UPDATE invitation_outbox
                SET status = 'CANCELLED',
                    token_encrypted = NULL,
                    completed_at = CURRENT_TIMESTAMP,
                    updated_at = CURRENT_TIMESTAMP,
                    last_error = 'INVITATION_UNAVAILABLE'
                WHERE id = ?
                  AND status = 'PENDING'
                """, eventId);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void retry(UUID eventId, int delaySeconds, String reason) {
        database.update("""
                UPDATE invitation_outbox
                SET attempts = attempts + 1,
                    next_attempt_at = CURRENT_TIMESTAMP
                        + (? * INTERVAL '1 second'),
                    publish_after = CURRENT_TIMESTAMP
                        + (? * INTERVAL '1 second'),
                    updated_at = CURRENT_TIMESTAMP,
                    last_error = ?
                WHERE id = ?
                  AND status = 'PENDING'
                """,
                delaySeconds,
                delaySeconds,
                reason,
                eventId
        );
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void dead(UUID eventId, String reason) {
        database.update("""
                UPDATE invitation_outbox
                SET status = 'DEAD_PENDING',
                    attempts = attempts + 1,
                    token_encrypted = NULL,
                    next_attempt_at = CURRENT_TIMESTAMP,
                    publish_after = CURRENT_TIMESTAMP,
                    updated_at = CURRENT_TIMESTAMP,
                    last_error = ?
                WHERE id = ?
                  AND status = 'PENDING'
                """, reason, eventId);
    }

    private EncryptionContext context(UUID institutionId, UUID eventId) {
        return new EncryptionContext(
                institutionId,
                eventId,
                "invitation_outbox.token"
        );
    }
}