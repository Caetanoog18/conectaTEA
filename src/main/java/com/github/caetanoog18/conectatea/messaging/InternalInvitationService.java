package com.github.caetanoog18.conectatea.messaging;

import com.github.caetanoog18.conectatea.identity.invitation.Invitation;
import com.github.caetanoog18.conectatea.identity.invitation.InvitationRepository;
import com.github.caetanoog18.conectatea.identity.invitation.InvitationTokenService;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
@ConditionalOnProperty(
        name = "app.notification.external",
        havingValue = "true"
)
public class InternalInvitationService {
    private final InvitationOutbox outbox;
    private final InvitationRepository invitations;
    private final InvitationTokenService tokens;
    private final JdbcTemplate database;
    private final Clock clock;

    public InternalInvitationService(
            InvitationOutbox outbox,
            InvitationRepository invitations,
            InvitationTokenService tokens,
            JdbcTemplate database,
            Clock clock
    ) {
        this.outbox = outbox;
        this.invitations = invitations;
        this.tokens = tokens;
        this.database = database;
        this.clock = clock;
    }

    public record Delivery(String email, String token, Instant expiresAt) {
        @Override
        public String toString() {
            return "Delivery[REDACTED]";
        }
    }

    @Transactional(timeout = 10)
    public Optional<Delivery> prepare(UUID eventId) {
        var candidate = outbox.lockPending(eventId);

        if (candidate.isEmpty()) {
            String status = database.query("""
                    SELECT status
                    FROM invitation_outbox
                    WHERE id = ?
                    """,
                    (rs, row) -> rs.getString("status"),
                    eventId
            ).stream().findFirst().orElse(null);

            if ("PENDING".equals(status)) {
                throw new IllegalStateException("Event not ready");
            }

            return Optional.empty();
        }

        var pending = candidate.get();

        String token = outbox.decrypt(pending);

        Invitation invitation = invitations
                .findByTokenHashForUpdate(tokens.hash(token))
                .orElse(null);

        if (invitation == null
                || !invitation.id().equals(pending.invitationId())
                || !invitation.institutionId().equals(
                pending.institutionId()
        )
                || !invitation.isAvailableAt(clock.instant())
                || !invitations.hasActiveAdministrator(
                invitation.institutionId(),
                invitation.invitedBy()
        )) {
            outbox.cancel(eventId);
            return Optional.empty();
        }

        return Optional.of(new Delivery(
                invitation.email(),
                token,
                invitation.expiresAt()
        ));
    }

    @Transactional(timeout = 10)
    public boolean report(
            UUID eventId,
            String status,
            int attempts
    ) {
        if (attempts < 0 || attempts > 100) {
            throw new IllegalArgumentException("Invalid attempts");
        }

        if (!"SENT".equals(status)
                && !"DEAD".equals(status)
                && !"CANCELLED".equals(status)) {
            throw new IllegalArgumentException("Invalid status");
        }

        if (!"CANCELLED".equals(status) && attempts == 0) {
            throw new IllegalArgumentException("Missing attempts");
        }

        String current = database.query("""
                SELECT status
                FROM invitation_outbox
                WHERE id = ?
                FOR UPDATE
                """,
                (rs, row) -> rs.getString("status"),
                eventId
        ).stream().findFirst().orElse(null);

        if (current == null) {
            return "CANCELLED".equals(status);
        }

        if (!"PENDING".equals(current)) {
            return current.equals(status)
                    || ("DEAD_PENDING".equals(current)
                    && "DEAD".equals(status))
                    || "CANCELLED".equals(status);
        }

        String target = "DEAD".equals(status)
                ? "DEAD_PENDING"
                : status;

        String error = switch (status) {
            case "DEAD" -> "SMTP_UNAVAILABLE";
            case "CANCELLED" -> "INVITATION_UNAVAILABLE";
            default -> null;
        };

        return database.update("""
                UPDATE invitation_outbox
                SET status = ?,
                    attempts = ?,
                    token_encrypted = NULL,
                    last_error = ?,
                    next_attempt_at = CURRENT_TIMESTAMP,
                    publish_after = CURRENT_TIMESTAMP,
                    completed_at = CASE
                        WHEN ? = 'DEAD_PENDING' THEN NULL
                        ELSE clock_timestamp()
                    END,
                    updated_at = clock_timestamp()
                WHERE id = ?
                  AND status = 'PENDING'
                """,
                target,
                attempts,
                error,
                target,
                eventId
        ) == 1;
    }
}