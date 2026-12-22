package com.github.caetanoog18.conectatea.concurrency;

import com.github.caetanoog18.conectatea.TestcontainersConfiguration;
import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import com.github.caetanoog18.conectatea.identity.invitation.Invitation;
import com.github.caetanoog18.conectatea.identity.invitation.InvitationRepository;
import com.github.caetanoog18.conectatea.support.CryptoFixtures;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {
        "app.security.jwt.secret=" +
                "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.bootstrap.admin.email=",
        "app.bootstrap.admin.password=",
        "app.bootstrap.admin.cpf="
})
class InvitationConcurrencyIntegrationTest {

    private static final int WORKERS = 8;

    private static final int TIMEOUT_SECONDS = 30;

    @Autowired
    private InvitationRepository invitations;

    @Autowired
    private JdbcTemplate database;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private CryptoFixtures fixtures;

    private TransactionTemplate transaction;

    private UUID institutionId;

    private UUID administratorId;

    private UUID invitationId;

    private String email;

    private String tokenHash;

    @BeforeEach
    void setUp() {

        transaction = new TransactionTemplate(transactionManager);

        transaction.setTimeout(TIMEOUT_SECONDS);

        institutionId = UUID.randomUUID();

        invitationId = UUID.randomUUID();

        email = invitationId + "@example.org";

        tokenHash = UUID.randomUUID().toString()
                .replace("-", "")
                .repeat(2);

        database.update("""
                INSERT INTO institutions (
                    id,
                    name,
                    email,
                    city,
                    state
                )
                VALUES (?, ?, ?, ?, ?)
                """,
                institutionId,
                "Concurrency School",
                institutionId + "@example.org",
                "Blumenau",
                "SC"
        );

        administratorId = fixtures.user(
                "Concurrency Administrator",
                UUID.randomUUID() + "@example.org",
                "test-hash",
                "ADMINISTRATOR"
        ).getId();

        Instant now = Instant.now();

        Invitation invitation = new Invitation(
                invitationId,
                institutionId,
                administratorId,
                email,
                UserRole.TEACHER,
                now.plusSeconds(3600),
                null,
                null
        );

        invitations.save(
                invitation,
                tokenHash,
                now
        );
    }

    @AfterEach
    void cleanUp() {

        transaction.executeWithoutResult(status -> {

            database.update("""
                    DELETE FROM user_invitations
                    WHERE institution_id = ?
                    """,
                    institutionId
            );

            if (administratorId != null) {

                database.update("""
                        DELETE FROM users
                        WHERE id = ?
                        """,
                        administratorId
                );
            }

            database.update("""
                    DELETE FROM institutions
                    WHERE id = ?
                    """,
                    institutionId
            );
        });
    }

    @Test
    void shouldAcceptInvitationOnlyOnceUnderConcurrency()
            throws Exception {

        List<Boolean> results = executeConcurrently(() -> {

            Boolean accepted = transaction.execute(status -> {

                Invitation invitation = invitations
                        .findByTokenHashForUpdate(tokenHash)
                        .orElseThrow();

                Instant now = Instant.now();

                if (!invitation.isAvailableAt(now)) {
                    return false;
                }

                return invitations.markAccepted(
                        invitation.id(),
                        now
                );
            });

            return Boolean.TRUE.equals(accepted);
        });

        long successful = results.stream()
                .filter(Boolean::booleanValue)
                .count();

        assertThat(successful).isEqualTo(1);

        assertThat(results)
                .hasSize(WORKERS);

        Integer accepted = database.queryForObject("""
                SELECT COUNT(*)
                FROM user_invitations
                WHERE id = ?
                  AND accepted_at IS NOT NULL
                  AND revoked_at IS NULL
                """,
                Integer.class,
                invitationId
        );

        assertThat(accepted).isEqualTo(1);
    }

    @Test
    void shouldProtectConditionalUpdateWithoutExplicitReadLock()
            throws Exception {

        List<Boolean> results = executeConcurrently(() -> {

            Boolean accepted = transaction.execute(
                    status -> invitations.markAccepted(
                            invitationId,
                            Instant.now()
                    )
            );

            return Boolean.TRUE.equals(accepted);
        });

        long successful = results.stream()
                .filter(Boolean::booleanValue)
                .count();

        assertThat(successful).isEqualTo(1);
    }

    @Test
    void shouldRejectRevokedInvitationUnderConcurrency()
            throws Exception {

        invitations.revokePending(
                institutionId,
                email,
                Instant.now()
        );

        List<Boolean> results = executeConcurrently(() -> {

            Boolean accepted = transaction.execute(
                    status -> invitations.markAccepted(
                            invitationId,
                            Instant.now()
                    )
            );

            return Boolean.TRUE.equals(accepted);
        });

        assertThat(results)
                .containsOnly(false);
    }

    @Test
    void shouldRejectExpiredInvitationUnderConcurrency()
            throws Exception {

        database.update("""
                UPDATE user_invitations
                SET created_at = CURRENT_TIMESTAMP - INTERVAL '2 days',
                    expires_at = CURRENT_TIMESTAMP - INTERVAL '1 day'
                WHERE id = ?
                """,
                invitationId
        );

        List<Boolean> results = executeConcurrently(() -> {

            Boolean accepted = transaction.execute(
                    status -> invitations.markAccepted(
                            invitationId,
                            Instant.now()
                    )
            );

            return Boolean.TRUE.equals(accepted);
        });

        assertThat(results)
                .containsOnly(false);
    }

    @Test
    void shouldPreserveInvitationAfterTransactionRollback() {

        transaction.executeWithoutResult(status -> {

            boolean accepted = invitations.markAccepted(
                    invitationId,
                    Instant.now()
            );

            assertThat(accepted).isTrue();

            status.setRollbackOnly();
        });

        Boolean available = transaction.execute(status ->
                invitations.findByTokenHashForUpdate(tokenHash)
                        .orElseThrow()
                        .isAvailableAt(Instant.now())
        );

        assertThat(available).isTrue();
    }

    private List<Boolean> executeConcurrently(
            BooleanSupplier operation
    ) throws Exception {

        CountDownLatch ready = new CountDownLatch(WORKERS);

        CountDownLatch start = new CountDownLatch(1);

        ExecutorService executor =
                Executors.newFixedThreadPool(WORKERS);

        List<Future<Boolean>> futures = new ArrayList<>();

        try {

            for (int i = 0; i < WORKERS; i++) {

                futures.add(executor.submit(() -> {

                    ready.countDown();

                    if (!start.await(
                            TIMEOUT_SECONDS,
                            TimeUnit.SECONDS
                    )) {
                        throw new IllegalStateException(
                                "Start timeout"
                        );
                    }

                    return operation.getAsBoolean();
                }));
            }

            assertThat(
                    ready.await(
                            TIMEOUT_SECONDS,
                            TimeUnit.SECONDS
                    )
            ).isTrue();

            start.countDown();

            List<Boolean> results = new ArrayList<>();

            for (Future<Boolean> future : futures) {

                results.add(
                        future.get(
                                TIMEOUT_SECONDS,
                                TimeUnit.SECONDS
                        )
                );
            }

            return results;

        } finally {

            start.countDown();

            executor.shutdownNow();

            if (!executor.awaitTermination(
                    TIMEOUT_SECONDS,
                    TimeUnit.SECONDS
            )) {
                throw new IllegalStateException(
                        "Executor did not terminate"
                );
            }
        }
    }
}