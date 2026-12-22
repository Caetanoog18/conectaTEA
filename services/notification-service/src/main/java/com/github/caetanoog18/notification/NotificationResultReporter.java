package com.github.caetanoog18.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;

@Service
@ConditionalOnProperty(
        name = "notification.enabled",
        havingValue = "true"
)
public class NotificationResultReporter {
    private static final Logger LOGGER = LoggerFactory.getLogger(NotificationResultReporter.class);
    private final NotificationInbox inbox;
    private final InvitationApiClient api;

    public NotificationResultReporter(NotificationInbox inbox, InvitationApiClient api) {
        this.inbox = inbox;
        this.api = api;
    }

    @Scheduled(fixedDelayString = "${notification.poll-ms}", initialDelay = 3000)
    public void report() {
        for (int i = 0; i < 20; i++) {
            var candidate = inbox.claimResult();

            if (candidate.isEmpty()) {
                return;
            }

            var result = candidate.get();

            try {
                api.report(result);
                inbox.reported(result.eventId());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            } catch (IOException exception) {
                LOGGER.warn("Notification result reporting failed");
                return;
            }
        }
    }
}