package com.github.caetanoog18.conectatea.messaging;

import com.github.caetanoog18.conectatea.TestcontainersConfiguration;
import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import com.github.caetanoog18.conectatea.identity.invitation.Invitation;
import com.github.caetanoog18.conectatea.identity.invitation.InvitationRepository;
import com.github.caetanoog18.conectatea.identity.invitation.InvitationTokenService;
import com.github.caetanoog18.conectatea.privacy.crypto.DataEncryptionService;
import com.github.caetanoog18.conectatea.support.CryptoFixtures;
import com.github.caetanoog18.conectatea.support.RegistrationIntegrationSupport;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.security.jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=",
        "app.bootstrap.admin.cpf=",
        "app.messaging.enabled=false"
})
@Transactional
class InvitationOutboxIntegrationTest extends RegistrationIntegrationSupport {
    @Autowired
    private JdbcTemplate database;

    @Autowired
    private DataEncryptionService encryption;

    @Autowired
    private InvitationRepository invitations;

    @Autowired
    private InvitationTokenService tokens;

    @Autowired
    private CryptoFixtures fixtures;

    @Test
    void shouldPersistAndRecoverProtectedToken() {
        InvitationOutbox outbox = new InvitationOutbox(database, encryption);

        String token = tokens.generate();
        Invitation invitation = createInvitation(token);

        outbox.enqueue(invitation, token);

        UUID eventId = eventId(invitation.id());

        var pending = outbox.lockPending(eventId).orElseThrow();

        assertThat(outbox.decrypt(pending)).isEqualTo(token);
        assertThat(pending.institutionId()).isEqualTo(invitation.institutionId());
        assertThat(pending.attempts()).isZero();
    }

    @Test
    void shouldRemoveTokenAfterSuccessfulDelivery() {
        InvitationOutbox outbox = new InvitationOutbox(database, encryption);

        String token = tokens.generate();
        Invitation invitation = createInvitation(token);

        outbox.enqueue(invitation, token);

        UUID eventId = eventId(invitation.id());

        outbox.sent(eventId);

        assertThat(outbox.lockPending(eventId)).isEmpty();

        Integer count = database.queryForObject("""
                SELECT COUNT(*)
                FROM invitation_outbox
                WHERE id = ?
                  AND status = 'SENT'
                  AND token_encrypted IS NULL
                  AND completed_at IS NOT NULL
                """,
                Integer.class,
                eventId
        );

        assertThat(count).isEqualTo(1);
    }

    @Test
    void shouldReservePublicationOnlyOnceDuringLease() {
        InvitationOutbox outbox = new InvitationOutbox(database, encryption);

        String token = tokens.generate();
        Invitation invitation = createInvitation(token);

        outbox.enqueue(invitation, token);

        UUID eventId = eventId(invitation.id());

        assertThat(outbox.claim().orElseThrow().id()).isEqualTo(eventId);
        assertThat(outbox.claim()).isEmpty();
    }

    @Test
    void shouldDelayRetry() {
        InvitationOutbox outbox = new InvitationOutbox(database, encryption);

        String token = tokens.generate();
        Invitation invitation = createInvitation(token);

        outbox.enqueue(invitation, token);

        UUID eventId = eventId(invitation.id());

        outbox.retry(eventId, 60, "SMTP_UNAVAILABLE");

        assertThat(outbox.lockPending(eventId)).isEmpty();
        assertThat(outbox.claim()).isEmpty();
    }

    @Test
    void shouldRemoveTokenWhenAttemptsAreExhausted() {
        InvitationOutbox outbox = new InvitationOutbox(database, encryption);

        String token = tokens.generate();
        Invitation invitation = createInvitation(token);

        outbox.enqueue(invitation, token);

        UUID eventId = eventId(invitation.id());

        outbox.dead(eventId, "SMTP_UNAVAILABLE");

        var publication = outbox.claim().orElseThrow();

        assertThat(publication.status()).isEqualTo("DEAD_PENDING");

        outbox.confirmed(publication);

        String status = database.queryForObject("""
                SELECT status
                FROM invitation_outbox
                WHERE id = ?
                  AND token_encrypted IS NULL
                """,
                String.class,
                eventId
        );

        assertThat(status).isEqualTo("DEAD");
    }

    @Test
    void shouldRollbackInvitationAndOutboxTogether() throws Exception {
        InvitationOutbox outbox = new InvitationOutbox(database, encryption);

        String token = tokens.generate();
        UUID id = UUID.randomUUID();

        var dataSource = java.util.Objects.requireNonNull(database.getDataSource());
        var connection = org.springframework.jdbc.datasource.DataSourceUtils
                .getConnection(dataSource);

        try {
            var savepoint = connection.setSavepoint();

            Invitation invitation = createInvitation(id, token);
            outbox.enqueue(invitation, token);

            assertThat(countEvents(id)).isEqualTo(1);

            connection.rollback(savepoint);
            connection.releaseSavepoint(savepoint);

            assertThat(countEvents(id)).isZero();

            Integer invitationsCount = database.queryForObject(
                    "SELECT COUNT(*) FROM user_invitations WHERE id = ?",
                    Integer.class,
                    id
            );

            assertThat(invitationsCount).isZero();
        } finally {
            org.springframework.jdbc.datasource.DataSourceUtils
                    .releaseConnection(connection, dataSource);
        }
    }

    private Invitation createInvitation(String token) {
        return createInvitation(UUID.randomUUID(), token);
    }

    private Invitation createInvitation(UUID id, String token) {
        UUID administrator = database.queryForObject("""
                SELECT user_id
                FROM institution_memberships
                WHERE institution_id = ?
                  AND role = 'ADMINISTRATOR'
                  AND active = TRUE
                LIMIT 1
                """,
                UUID.class,
                fixtures.school()
        );

        Instant now = Instant.now();

        Invitation invitation = new Invitation(
                id,
                fixtures.school(),
                administrator,
                id + "@example.org",
                UserRole.TEACHER,
                now.plusSeconds(3600),
                null,
                null
        );

        invitations.save(invitation, tokens.hash(token), now);

        return invitation;
    }

    private UUID eventId(UUID invitationId) {
        return database.queryForObject("""
                SELECT id
                FROM invitation_outbox
                WHERE invitation_id = ?
                """,
                UUID.class,
                invitationId
        );
    }

    private int countEvents(UUID invitationId) {
        return database.queryForObject("""
                SELECT COUNT(*)
                FROM invitation_outbox
                WHERE invitation_id = ?
                """,
                Integer.class,
                invitationId
        );
    }
}