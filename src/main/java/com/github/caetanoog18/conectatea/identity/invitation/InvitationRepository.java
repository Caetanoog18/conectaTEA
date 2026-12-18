package com.github.caetanoog18.conectatea.identity.invitation;

import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public class InvitationRepository {
    private final JdbcTemplate database;

    public InvitationRepository(JdbcTemplate database) {
        this.database = database;
    }

    public void save(Invitation invitation, String tokenHash, Instant createdAt) {
        database.update("""
                INSERT INTO user_invitations (
                    id,
                    institution_id,
                    invited_by,
                    email,
                    role,
                    token_hash,
                    created_at,
                    expires_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                invitation.id(),
                invitation.institutionId(),
                invitation.invitedBy(),
                invitation.email(),
                invitation.role().name(),
                tokenHash,
                Timestamp.from(createdAt),
                Timestamp.from(invitation.expiresAt())
        );
    }

    public Optional<Invitation> findByTokenHashForUpdate(String tokenHash) {
        return database.query("""
                SELECT
                    id,
                    institution_id,
                    invited_by,
                    email,
                    role,
                    expires_at,
                    accepted_at,
                    revoked_at
                FROM user_invitations
                WHERE token_hash = ?
                FOR UPDATE
                """,
                this::mapInvitation,
                tokenHash
        ).stream().findFirst();
    }

    public void revokePending(UUID institutionId, String email, Instant now) {
        database.update("""
                UPDATE user_invitations
                SET revoked_at = ?
                WHERE institution_id = ?
                  AND email = ?
                  AND accepted_at IS NULL
                  AND revoked_at IS NULL
                """,
                Timestamp.from(now),
                institutionId,
                email
        );
    }

    public boolean markAccepted(UUID invitationId, Instant now) {
        return database.update("""
                UPDATE user_invitations
                SET accepted_at = ?
                WHERE id = ?
                  AND accepted_at IS NULL
                  AND revoked_at IS NULL
                  AND expires_at > ?
                """,
                Timestamp.from(now),
                invitationId,
                Timestamp.from(now)
        ) == 1;
    }

    public boolean hasActiveAdministrator(UUID institutionId, UUID userId) {
        return Boolean.TRUE.equals(
                database.queryForObject("""
                        SELECT EXISTS (
                            SELECT 1
                            FROM institution_memberships m
                            JOIN users u ON u.id = m.user_id
                            WHERE m.institution_id = ?
                              AND m.user_id = ?
                              AND m.role = 'ADMINISTRATOR'
                              AND m.active = TRUE
                              AND u.active = TRUE
                        )
                        """,
                        Boolean.class,
                        institutionId,
                        userId
                )
        );
    }

    private Invitation mapInvitation(ResultSet result, int rowNumber) throws SQLException {
        return new Invitation(
                result.getObject("id", UUID.class),
                result.getObject("institution_id", UUID.class),
                result.getObject("invited_by", UUID.class),
                result.getString("email"),
                UserRole.valueOf(result.getString("role")),
                result.getTimestamp("expires_at").toInstant(),
                readInstant(result, "accepted_at"),
                readInstant(result, "revoked_at")
        );
    }

    private Instant readInstant(ResultSet result, String column) throws SQLException {
        Timestamp timestamp = result.getTimestamp(column);
        return timestamp == null ? null : timestamp.toInstant();
    }
}