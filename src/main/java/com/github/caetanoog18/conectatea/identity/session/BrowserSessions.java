package com.github.caetanoog18.conectatea.identity.session;
import com.github.caetanoog18.conectatea.privacy.crypto.DataLookupService;
import com.github.caetanoog18.conectatea.privacy.protection.FieldProtectionService;
import com.github.caetanoog18.conectatea.privacy.protection.ProtectedField;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

@Service
public class BrowserSessions {
    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate database;

    private final DataLookupService lookup;

    private final FieldProtectionService protection;

    public BrowserSessions(
            JdbcTemplate database,
            DataLookupService lookup,
            FieldProtectionService protection
    ) {
        this.lookup = lookup;
        this.protection = protection;
        this.database = database;
    }

    public record Profile(
            String email,
            String role,
            UUID institutionId,
            String schoolName,
            UUID contextId
    ) {
    }

    public record Credentials(
            String access,
            String refresh,
            Profile profile
    ) {
        @Override
        public String toString() {
            return "Browser credentials";
        }
    }

    private record Rotation(
            UUID sessionId,
            boolean consumed,
            UUID contextId
    ) {
    }

    @Transactional
    public Credentials open(Jwt login, String previous) {
        revoke(previous);

        database.update("""
                DELETE FROM browser_sessions
                WHERE expires_at <= now()
                """);

        UUID id = UUID.randomUUID();
        String access = secret();

        Number version = login.getClaim("token_version");

        database.update("""
                INSERT INTO browser_sessions (
                    id,
                    user_id,
                    token_version,
                    context_id,
                    access_hash,
                    access_until,
                    expires_at
                )
                SELECT
                    ?,
                    id,
                    token_version,
                    ?,
                    ?,
                    now() + interval '10 minutes',
                    now() + interval '8 hours'
                FROM users
                WHERE email_lookup = ?
                  AND active
                  AND token_version = ?
                """,
                id,
                UUID.randomUUID(),
                hash(access),
                lookup.emailIndex(login.getSubject()),
                version.longValue()
        );

        return issue(id, access);
    }

    public Optional<Profile> find(String access) {
        if (access == null) {
            return Optional.empty();
        }

        return database.query("""
                SELECT
                    u.email_encrypted,
                    u.role,
                    s.school_id,
                    i.name,
                    s.context_id,
                    u.id
                FROM browser_sessions s
                JOIN users u
                    ON s.user_id = u.id
                    AND u.active
                    AND u.token_version = s.token_version
                LEFT JOIN institutions i
                    ON i.id = s.school_id
                WHERE s.access_hash = ?
                  AND NOT s.revoked
                  AND s.access_until > now()
                  AND s.expires_at > now()
                  AND (
                      s.school_id IS NULL
                      OR EXISTS (
                          SELECT 1
                          FROM institution_memberships m
                          WHERE m.user_id = u.id
                            AND m.institution_id = s.school_id
                            AND m.active
                            AND m.role = u.role
                      )
                  )
                """,
                (row, index) -> new Profile(
                        protection.recoverText(
                                FieldProtectionService.GLOBAL_SCOPE,
                                row.getObject(6, UUID.class),
                                ProtectedField.USER_EMAIL,
                                row.getBytes(1)
                        ),
                        row.getString(2),
                        row.getObject(3, UUID.class),
                        row.getString(4),
                        row.getObject(5, UUID.class)
                ),
                hash(access)
        ).stream().findFirst();
    }

    @Transactional
    public Optional<Profile> select(
            String access,
            UUID context,
            UUID school
    ) {
        int updated = database.update("""
                UPDATE browser_sessions s
                SET school_id = ?,
                    context_id = ?
                WHERE access_hash = ?
                  AND context_id = ?
                  AND NOT revoked
                  AND access_until > now()
                  AND expires_at > now()
                  AND EXISTS (
                      SELECT 1
                      FROM institution_memberships m
                      JOIN users u ON u.id = m.user_id
                      WHERE m.institution_id = ?
                        AND m.user_id = s.user_id
                        AND m.active
                        AND u.active
                        AND u.token_version = s.token_version
                        AND m.role = u.role
                  )
                """,
                school,
                UUID.randomUUID(),
                hash(access),
                context,
                school
        );

        return updated == 1
                ? find(access)
                : Optional.empty();
    }

    @Transactional
    public Optional<Credentials> rotate(
            String refresh,
            String context
    ) {
        if (refresh == null) {
            return Optional.empty();
        }

        String digest = hash(refresh);

        var matches = database.query("""
                SELECT
                    s.id,
                    t.consumed,
                    s.context_id
                FROM browser_sessions s
                JOIN browser_refresh_tokens t
                    ON t.session_id = s.id
                JOIN users u
                    ON u.id = s.user_id
                    AND u.active
                    AND u.token_version = s.token_version
                WHERE t.token_hash = ?
                  AND NOT s.revoked
                  AND s.expires_at > now()
                FOR UPDATE OF s, t
                """,
                (row, index) -> new Rotation(
                        row.getObject(1, UUID.class),
                        row.getBoolean(2),
                        row.getObject(3, UUID.class)
                ),
                digest
        );

        if (matches.isEmpty()) {
            return Optional.empty();
        }

        Rotation rotation = matches.getFirst();

        if (rotation.consumed()) {
            revoke(refresh);
            return Optional.empty();
        }

        if (!context.equals("restore")
                && !context.equals(rotation.contextId().toString())) {
            return Optional.empty();
        }

        database.update("""
                UPDATE browser_refresh_tokens
                SET consumed = TRUE
                WHERE token_hash = ?
                """,
                digest
        );

        String access = secret();

        database.update("""
                UPDATE browser_sessions s
                SET access_hash = ?,
                    access_until = now() + interval '10 minutes',
                    school_id = CASE
                        WHEN EXISTS (
                            SELECT 1
                            FROM institution_memberships m
                            JOIN users u ON u.id = m.user_id
                            WHERE m.user_id = s.user_id
                              AND m.institution_id = s.school_id
                              AND m.active
                              AND m.role = u.role
                        )
                        THEN school_id
                        ELSE NULL
                    END
                WHERE id = ?
                """,
                hash(access),
                rotation.sessionId()
        );

        return Optional.of(issue(rotation.sessionId(), access));
    }

    public void revoke(String refresh) {
        if (refresh == null) {
            return;
        }

        database.update("""
                UPDATE browser_sessions
                SET revoked = TRUE
                WHERE id = (
                    SELECT session_id
                    FROM browser_refresh_tokens
                    WHERE token_hash = ?
                )
                """,
                hash(refresh)
        );
    }

    private Credentials issue(UUID id, String access) {
        Profile profile = find(access).orElseThrow();
        String refresh = secret();

        database.update("""
                INSERT INTO browser_refresh_tokens (
                    session_id,
                    token_hash
                )
                VALUES (?, ?)
                """,
                id,
                hash(refresh)
        );

        return new Credentials(access, refresh, profile);
    }

    private static String secret() {
        byte[] bytes = new byte[32];

        RANDOM.nextBytes(bytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
    }

    private static String hash(String value) {
        try {
            byte[] digest = MessageDigest
                    .getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}