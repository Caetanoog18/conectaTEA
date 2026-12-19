package com.github.caetanoog18.conectatea.privacy.retention;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
@ConditionalOnProperty(
        prefix = "app.privacy.retention",
        name = "enabled",
        havingValue = "true"
)
public class SessionRetentionScheduler {
    private static final Logger log = LoggerFactory.getLogger(SessionRetentionScheduler.class);

    private final SessionRetentionService retention;

    public SessionRetentionScheduler(SessionRetentionService retention) {
        this.retention = retention;
    }

    @Scheduled(
            cron = "${app.privacy.retention.cron:0 0 3 * * *}",
            zone = "America/Sao_Paulo"
    )
    public void execute() {
        int removed = retention.purgeExpiredSessions();

        log.info("Session retention completed. Removed={}", removed);
    }
}