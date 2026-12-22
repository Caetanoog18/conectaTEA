package com.github.caetanoog18.notification;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NotificationWorkerTest {
    private NotificationInbox inbox;
    private InvitationApiClient api;
    private NotificationMailService mail;
    private NotificationWorker worker;

    private NotificationInbox.Job job;
    private InvitationApiClient.Delivery delivery;

    @BeforeEach
    void setup() {
        inbox = mock(NotificationInbox.class);
        api = mock(InvitationApiClient.class);
        mail = mock(NotificationMailService.class);

        worker = new NotificationWorker(
                inbox,
                api,
                mail,
                5,
                10
        );

        job = new NotificationInbox.Job(
                UUID.randomUUID(),
                UUID.randomUUID(),
                0
        );

        delivery = new InvitationApiClient.Delivery(
                "test@example.org",
                "test-token",
                Instant.now().plusSeconds(3600)
        );
    }

    @Test
    void shouldDeliverNotification() throws Exception {
        when(api.prepare(job.eventId()))
                .thenReturn(Optional.of(delivery));

        when(inbox.owns(job)).thenReturn(true);

        when(inbox.complete(job, "SENT", null))
                .thenReturn(true);

        assertTrue(worker.deliver(job));

        verify(mail).send(delivery);
        verify(inbox).complete(job, "SENT", null);
    }

    @Test
    void shouldCancelUnavailableInvitation() throws Exception {
        when(api.prepare(job.eventId()))
                .thenReturn(Optional.empty());

        worker.deliver(job);

        verify(inbox).complete(
                job,
                "CANCELLED",
                "INVITATION_UNAVAILABLE"
        );

        verifyNoInteractions(mail);
    }

    @Test
    void shouldDeferWhenApiIsUnavailable() throws Exception {
        when(api.prepare(job.eventId()))
                .thenThrow(new IOException());

        assertFalse(worker.deliver(job));

        verify(inbox).defer(job, "API_UNAVAILABLE");
        verifyNoInteractions(mail);
    }

    @Test
    void shouldRetrySmtpFailure() throws Exception {
        when(api.prepare(job.eventId()))
                .thenReturn(Optional.of(delivery));

        when(inbox.owns(job)).thenReturn(true);

        doThrow(new IllegalStateException())
                .when(mail).send(delivery);

        worker.deliver(job);

        verify(inbox).retry(
                job,
                "SMTP_UNAVAILABLE",
                10
        );
    }

    @Test
    void shouldStopAfterMaximumAttempts() throws Exception {
        var lastAttempt = new NotificationInbox.Job(
                job.eventId(),
                job.owner(),
                4
        );

        when(api.prepare(lastAttempt.eventId()))
                .thenReturn(Optional.of(delivery));

        when(inbox.owns(lastAttempt)).thenReturn(true);

        doThrow(new IllegalStateException())
                .when(mail).send(delivery);

        worker.deliver(lastAttempt);

        verify(inbox).complete(
                lastAttempt,
                "DEAD",
                "SMTP_UNAVAILABLE"
        );
    }

    @Test
    void shouldIgnoreLostReservation() throws Exception {
        when(api.prepare(job.eventId()))
                .thenReturn(Optional.of(delivery));

        when(inbox.owns(job)).thenReturn(false);

        worker.deliver(job);

        verifyNoInteractions(mail);
    }

    @Test
    void shouldRejectExpiredInvitation() throws Exception {
        var expired = new InvitationApiClient.Delivery(
                "test@example.org",
                "test-token",
                Instant.now().minusSeconds(60)
        );

        when(api.prepare(job.eventId()))
                .thenReturn(Optional.of(expired));

        worker.deliver(job);

        verify(inbox).complete(
                job,
                "CANCELLED",
                "INVITATION_UNAVAILABLE"
        );

        verifyNoInteractions(mail);
    }

    @Test
    void shouldCalculateExponentialBackoff() {
        assertEquals(10, NotificationWorker.calculateDelay(10, 1));
        assertEquals(20, NotificationWorker.calculateDelay(10, 2));
        assertEquals(40, NotificationWorker.calculateDelay(10, 3));
        assertEquals(80, NotificationWorker.calculateDelay(10, 4));
    }

    @Test
    void shouldLimitBackoff() {
        assertEquals(
                3600,
                NotificationWorker.calculateDelay(300, 10)
        );
    }

    @Test
    void shouldRejectInvalidMaximumAttempts() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new NotificationWorker(
                        inbox,
                        api,
                        mail,
                        0,
                        10
                )
        );
    }
}