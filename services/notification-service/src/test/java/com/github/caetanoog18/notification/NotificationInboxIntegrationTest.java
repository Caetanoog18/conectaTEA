package com.github.caetanoog18.notification;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

@Testcontainers
@SpringBootTest(properties = {
        "notification.enabled=false",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
class NotificationInboxIntegrationTest {
    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add(
                "spring.datasource.url",
                POSTGRES::getJdbcUrl
        );

        registry.add(
                "spring.datasource.username",
                POSTGRES::getUsername
        );

        registry.add(
                "spring.datasource.password",
                POSTGRES::getPassword
        );
    }

    @Autowired
    NotificationInbox inbox;

    @Autowired
    JdbcTemplate database;

    @BeforeEach
    void clear() {
        database.update("DELETE FROM notification_inbox");
    }

    @Test
    void shouldRegisterEvent() {
        assertTrue(inbox.receive(UUID.randomUUID()));
    }

    @Test
    void shouldIgnoreDuplicateEvent() {
        UUID id = UUID.randomUUID();

        assertTrue(inbox.receive(id));
        assertFalse(inbox.receive(id));

        assertEquals(1, count());
    }

    @Test
    void shouldRejectConcurrentDuplicates() throws Exception {
        UUID id = UUID.randomUUID();

        try (var executor = Executors.newFixedThreadPool(4)) {
            Callable<Boolean> operation = () -> inbox.receive(id);

            var futures = executor.invokeAll(
                    List.of(operation, operation, operation, operation)
            );

            int inserted = 0;

            for (var future : futures) {
                if (future.get()) {
                    inserted++;
                }
            }

            assertEquals(1, inserted);
            assertEquals(1, count());
        }
    }

    @Test
    void shouldAcquireOnlyOnce() {
        inbox.receive(UUID.randomUUID());

        assertTrue(inbox.claim().isPresent());
        assertTrue(inbox.claim().isEmpty());
    }

    @Test
    void shouldRecoverExpiredReservation() {
        inbox.receive(UUID.randomUUID());

        var first = inbox.claim().orElseThrow();

        database.update("""
                UPDATE notification_inbox
                SET processing_until =
                    CURRENT_TIMESTAMP - INTERVAL '1 second'
                """);

        var second = inbox.claim().orElseThrow();

        assertEquals(first.eventId(), second.eventId());
        assertNotEquals(first.owner(), second.owner());

        assertFalse(inbox.owns(first));
        assertTrue(inbox.owns(second));

        assertFalse(inbox.complete(first, "SENT", null));
        assertTrue(inbox.complete(second, "SENT", null));
    }

    @Test
    void shouldScheduleRetry() {
        inbox.receive(UUID.randomUUID());

        var job = inbox.claim().orElseThrow();

        assertTrue(inbox.retry(job, "SMTP_UNAVAILABLE", 60));

        assertTrue(inbox.claim().isEmpty());
        assertEquals("PENDING", status());
    }

    @Test
    void shouldCompleteNotification() {
        inbox.receive(UUID.randomUUID());

        var job = inbox.claim().orElseThrow();

        assertTrue(inbox.complete(job, "SENT", null));
        assertEquals("SENT", status());
        assertTrue(inbox.claim().isEmpty());
    }

    @Test
    void shouldReportOnlyOnceAfterConfirmation() {
        inbox.receive(UUID.randomUUID());

        var job = inbox.claim().orElseThrow();

        inbox.complete(job, "SENT", null);

        var result = inbox.claimResult().orElseThrow();

        inbox.reported(result.eventId());

        assertTrue(inbox.claimResult().isEmpty());
    }

    @Test
    void shouldSupportDeadNotification() {
        inbox.receive(UUID.randomUUID());

        var job = inbox.claim().orElseThrow();

        inbox.complete(job, "DEAD", "SMTP_UNAVAILABLE");

        assertEquals("DEAD", status());

        assertEquals(
                "DEAD",
                inbox.claimResult().orElseThrow().status()
        );
    }

    @Test
    void shouldCancelNotification() {
        inbox.receive(UUID.randomUUID());

        var job = inbox.claim().orElseThrow();

        inbox.complete(
                job,
                "CANCELLED",
                "INVITATION_UNAVAILABLE"
        );

        assertEquals("CANCELLED", status());
    }

    private int count() {
        return database.queryForObject(
                "SELECT COUNT(*) FROM notification_inbox",
                Integer.class
        );
    }

    private String status() {
        return database.queryForObject(
                "SELECT status FROM notification_inbox",
                String.class
        );
    }
}