package com.github.caetanoog18.conectatea.messaging;

import com.github.caetanoog18.conectatea.identity.invitation.Invitation;
import com.github.caetanoog18.conectatea.identity.invitation.InvitationMailService;
import com.github.caetanoog18.conectatea.identity.invitation.InvitationRepository;
import com.github.caetanoog18.conectatea.identity.invitation.InvitationTokenService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.annotation.Profile;

import java.time.Clock;
import java.util.UUID;

@Service
@Profile("!distributed")
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true")
public class InvitationDeliveryService {
    private final InvitationOutbox outbox;
    private final InvitationRepository invitations;
    private final InvitationTokenService tokens;
    private final InvitationMailService mail;
    private final Clock clock;
    private final int maxAttempts;
    private final int baseDelaySeconds;

    public InvitationDeliveryService(
            InvitationOutbox outbox,
            InvitationRepository invitations,
            InvitationTokenService tokens,
            InvitationMailService mail,
            Clock clock,
            @Value("${app.messaging.max-attempts:5}") int maxAttempts,
            @Value("${app.messaging.base-delay-seconds:10}") int baseDelaySeconds
    ) {
        if (maxAttempts < 1 || maxAttempts > 10) {
            throw new IllegalArgumentException("Invalid maximum attempts");
        }

        if (baseDelaySeconds < 1 || baseDelaySeconds > 300) {
            throw new IllegalArgumentException("Invalid retry delay");
        }

        this.outbox = outbox;
        this.invitations = invitations;
        this.tokens = tokens;
        this.mail = mail;
        this.clock = clock;
        this.maxAttempts = maxAttempts;
        this.baseDelaySeconds = baseDelaySeconds;
    }

    @Transactional(timeout = 30)
    public void deliver(UUID eventId) {
        var candidate = outbox.lockPending(eventId);

        if (candidate.isEmpty()) {
            return;
        }

        InvitationOutbox.Pending pending = candidate.get();
        String token;

        try {
            token = outbox.decrypt(pending);
        } catch (RuntimeException exception) {
            registerFailure(pending, "TOKEN_UNAVAILABLE");
            return;
        }

        Invitation invitation = invitations
                .findByTokenHashForUpdate(tokens.hash(token))
                .orElse(null);

        if (invitation == null
                || !invitation.id().equals(pending.invitationId())
                || !invitation.institutionId().equals(pending.institutionId())
                || !invitation.isAvailableAt(clock.instant())) {
            outbox.cancel(eventId);
            return;
        }

        if (!invitations.hasActiveAdministrator(
                invitation.institutionId(), invitation.invitedBy()
        )) {
            outbox.cancel(eventId);
            return;
        }

        try {
            mail.send(invitation, token);
        } catch (RuntimeException exception) {
            registerFailure(pending, "SMTP_UNAVAILABLE");
            return;
        }

        outbox.sent(eventId);
    }

    private void registerFailure(InvitationOutbox.Pending pending, String reason) {
        int currentAttempt = pending.attempts() + 1;

        if (currentAttempt >= maxAttempts) {
            outbox.dead(pending.id(), reason);
            return;
        }

        int delay = calculateDelay(baseDelaySeconds, currentAttempt);
        outbox.retry(pending.id(), delay, reason);
    }

    static int calculateDelay(int baseDelaySeconds, int currentAttempt) {
        int exponent = Math.min(Math.max(currentAttempt - 1, 0), 10);
        return (int) Math.min(3600L, (long) baseDelaySeconds << exponent);
    }
}