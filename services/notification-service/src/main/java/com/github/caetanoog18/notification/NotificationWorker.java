package com.github.caetanoog18.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

@Service
@ConditionalOnProperty(
        name = "notification.enabled",
        havingValue = "true"
)
public class NotificationWorker {
    private static final Logger LOGGER = LoggerFactory.getLogger(NotificationWorker.class);
    private static final int BATCH_SIZE = 20;

    private final NotificationInbox inbox;
    private final InvitationApiClient api;
    private final NotificationMailService mail;
    private final int maxAttempts;
    private final int baseDelaySeconds;

    public NotificationWorker(
            NotificationInbox inbox,
            InvitationApiClient api,
            NotificationMailService mail,
            @Value("${notification.max-attempts}") int maxAttempts,
            @Value("${notification.base-delay-seconds}") int baseDelaySeconds
    ) {
        if (maxAttempts < 1 || maxAttempts > 10) {
            throw new IllegalArgumentException("Invalid maximum attempts");
        }

        if (baseDelaySeconds < 1 || baseDelaySeconds > 300) {
            throw new IllegalArgumentException("Invalid retry delay");
        }

        this.inbox = inbox;
        this.api = api;
        this.mail = mail;
        this.maxAttempts = maxAttempts;
        this.baseDelaySeconds = baseDelaySeconds;
    }

    @Scheduled(fixedDelayString = "${notification.poll-ms}", initialDelay = 3000)
    public void process() {
        for (int i = 0; i < BATCH_SIZE; i++) {
            var candidate = inbox.claim();

            if (candidate.isEmpty()) {
                return;
            }

            boolean proceed = deliver(candidate.get());

            if (!proceed) {
                return;
            }
        }
    }

    boolean deliver(NotificationInbox.Job job) {
        Optional<InvitationApiClient.Delivery> candidate;

        try {
            candidate = api.prepare(job.eventId());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            inbox.defer(job, "INTERRUPTED");
            return false;
        } catch (IOException exception) {
            inbox.defer(job, "API_UNAVAILABLE");
            return false;
        }

        if (candidate.isEmpty()) {
            inbox.complete(job, "CANCELLED", "INVITATION_UNAVAILABLE");

            return true;
        }

        var delivery = candidate.get();

        if (!delivery.expiresAt().isAfter(Instant.now())) {
            inbox.complete(job, "CANCELLED", "INVITATION_UNAVAILABLE");

            return true;
        }

        if (!inbox.owns(job)) {
            return true;
        }

        try {
            mail.send(delivery);
        } catch (RuntimeException exception) {
            failure(job);
            return true;
        }

        boolean completed = inbox.complete(job, "SENT", null);

        if (!completed) {
            LOGGER.error("Delivery completed after processing reservation changed");
        }

        return true;
    }

    private void failure(NotificationInbox.Job job) {
        int attempt = job.attempts() + 1;

        if (attempt >= maxAttempts) {
            inbox.complete(
                    job,
                    "DEAD",
                    "SMTP_UNAVAILABLE"
            );

            return;
        }

        int delay = calculateDelay(baseDelaySeconds, attempt);

        inbox.retry(
                job,
                "SMTP_UNAVAILABLE",
                delay
        );
    }

    static int calculateDelay(int base, int attempt) {
        int exponent = Math.min(Math.max(attempt - 1, 0), 10);

        return (int) Math.min(3600L, (long) base << exponent);
    }
}