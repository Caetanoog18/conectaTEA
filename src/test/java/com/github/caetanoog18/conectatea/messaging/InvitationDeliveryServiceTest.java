package com.github.caetanoog18.conectatea.messaging;

import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import com.github.caetanoog18.conectatea.identity.invitation.Invitation;
import com.github.caetanoog18.conectatea.identity.invitation.InvitationMailService;
import com.github.caetanoog18.conectatea.identity.invitation.InvitationRepository;
import com.github.caetanoog18.conectatea.identity.invitation.InvitationTokenService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.*;

class InvitationDeliveryServiceTest {
    private final InvitationOutbox outbox = mock(InvitationOutbox.class);
    private final InvitationRepository invitations = mock(InvitationRepository.class);
    private final InvitationTokenService tokens = mock(InvitationTokenService.class);
    private final InvitationMailService mail = mock(InvitationMailService.class);

    private final UUID eventId = UUID.randomUUID();
    private final UUID schoolId = UUID.randomUUID();
    private final UUID invitationId = UUID.randomUUID();
    private final UUID adminId = UUID.randomUUID();

    private final Instant now = Instant.parse("2026-12-21T12:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);

    private InvitationDeliveryService delivery;
    private Invitation invitation;

    @BeforeEach
    void setUp() {
        delivery = new InvitationDeliveryService(
                outbox, invitations, tokens, mail, clock, 5, 10
        );

        invitation = new Invitation(
                invitationId,
                schoolId,
                adminId,
                "teacher@example.org",
                UserRole.TEACHER,
                now.plusSeconds(3600),
                null,
                null
        );

        preparePending(0);

        when(tokens.hash("synthetic-token")).thenReturn("synthetic-hash");

        when(invitations.findByTokenHashForUpdate("synthetic-hash"))
                .thenReturn(Optional.of(invitation));

        when(invitations.hasActiveAdministrator(schoolId, adminId))
                .thenReturn(true);
    }

    @Test
    void shouldDeliverValidInvitation() {
        delivery.deliver(eventId);

        verify(mail).send(invitation, "synthetic-token");
        verify(outbox).sent(eventId);
    }

    @Test
    void shouldIgnoreAlreadyCompletedEvent() {
        when(outbox.lockPending(eventId)).thenReturn(Optional.empty());

        delivery.deliver(eventId);

        verifyNoInteractions(mail);
        verify(outbox, never()).sent(eventId);
    }

    @Test
    void shouldScheduleRetryAfterMailFailure() {
        doThrow(new IllegalStateException("Test failure"))
                .when(mail).send(invitation, "synthetic-token");

        delivery.deliver(eventId);

        verify(outbox).retry(eventId, 10, "SMTP_UNAVAILABLE");
        verify(outbox, never()).sent(eventId);
    }

    @Test
    void shouldMoveExhaustedEventToDeadState() {
        preparePending(4);

        doThrow(new IllegalStateException("Test failure")).when(mail).send(invitation, "synthetic-token");

        delivery.deliver(eventId);

        verify(outbox).dead(eventId, "SMTP_UNAVAILABLE");
        verify(outbox, never()).sent(eventId);
    }

    @Test
    void shouldCancelUnavailableInvitation() {
        when(invitations.findByTokenHashForUpdate("synthetic-hash")).thenReturn(Optional.empty());

        delivery.deliver(eventId);

        verify(outbox).cancel(eventId);
        verifyNoInteractions(mail);
    }

    @Test
    void shouldCancelInvitationForInactiveAdministrator() {
        when(invitations.hasActiveAdministrator(schoolId, adminId)).thenReturn(false);

        delivery.deliver(eventId);

        verify(outbox).cancel(eventId);
        verifyNoInteractions(mail);
    }

    @Test
    void shouldPreventCrossInstitutionDelivery() {
        Invitation otherSchool = new Invitation(
                invitationId,
                UUID.randomUUID(),
                adminId,
                "teacher@example.org",
                UserRole.TEACHER,
                now.plusSeconds(3600),
                null,
                null
        );

        when(invitations.findByTokenHashForUpdate("synthetic-hash"))
                .thenReturn(Optional.of(otherSchool));

        delivery.deliver(eventId);

        verify(outbox).cancel(eventId);
        verifyNoInteractions(mail);
    }

    @Test
    void shouldHandleDecryptionFailureWithoutSendingMail() {
        when(outbox.decrypt(any())).thenThrow(new IllegalStateException("Test failure"));

        delivery.deliver(eventId);

        verify(outbox).retry(eventId, 10, "TOKEN_UNAVAILABLE");
        verifyNoInteractions(mail);
    }

    private void preparePending(int attempts) {
        var pending = new InvitationOutbox.Pending(
                eventId,
                invitationId,
                schoolId,
                new byte[]{1, 2, 3},
                attempts
        );

        when(outbox.lockPending(eventId)).thenReturn(Optional.of(pending));
        when(outbox.decrypt(pending)).thenReturn("synthetic-token");
    }
}