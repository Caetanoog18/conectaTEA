package com.github.caetanoog18.notification.observability;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

@Component
@ConditionalOnProperty(
        name = "app.observability.enabled",
        havingValue = "true"
)
public class InboxMetrics {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(InboxMetrics.class);

    private static final List<String> STATUSES = List.of(
            "PENDING",
            "PROCESSING",
            "SENT",
            "DEAD",
            "CANCELLED"
    );

    private final JdbcTemplate database;

    private final Map<String, AtomicLong> events =
            new LinkedHashMap<>();

    private final AtomicLong oldestPending =
            new AtomicLong();

    private final AtomicLong retries =
            new AtomicLong();

    private final AtomicLong unreported =
            new AtomicLong();

    private final AtomicLong expiredReservations =
            new AtomicLong();

    private final AtomicLong collectionSuccess =
            new AtomicLong();

    private final AtomicLong collectionTimestamp =
            new AtomicLong();

    public InboxMetrics(
            JdbcTemplate database,
            MeterRegistry registry
    ) {
        this.database = database;

        for (String status : STATUSES) {

            AtomicLong value = new AtomicLong();

            events.put(status, value);

            Gauge.builder(
                            "conectatea.inbox.events",
                            value,
                            AtomicLong::doubleValue
                    )
                    .tag("status", status)
                    .description("Inbox events by status")
                    .register(registry);
        }

        register(
                registry,
                "conectatea.inbox.oldest.pending.seconds",
                oldestPending
        );

        register(
                registry,
                "conectatea.inbox.retries",
                retries
        );

        register(
                registry,
                "conectatea.inbox.unreported",
                unreported
        );

        register(
                registry,
                "conectatea.inbox.expired.reservations",
                expiredReservations
        );

        register(
                registry,
                "conectatea.inbox.collection.success",
                collectionSuccess
        );

        register(
                registry,
                "conectatea.inbox.collection.timestamp.seconds",
                collectionTimestamp
        );
    }

    private void register(
            MeterRegistry registry,
            String name,
            AtomicLong value
    ) {
        Gauge.builder(
                        name,
                        value,
                        AtomicLong::doubleValue
                )
                .register(registry);
    }

    @Scheduled(
            scheduler = "observabilityScheduler",
            fixedDelayString =
                    "${app.observability.refresh-ms:5000}",
            initialDelay = 3000
    )
    public void refresh() {

        try {

            Map<String, Long> counts =
                    new LinkedHashMap<>();

            database.query("""
                    SELECT
                        status,
                        COUNT(*) AS total
                    FROM notification_inbox
                    GROUP BY status
                    """,
                    rs -> {
                        counts.put(
                                rs.getString("status"),
                                rs.getLong("total")
                        );
                    }
            );

            Map<String, Object> summary =
                    database.queryForMap("""
                            SELECT
                                COALESCE(
                                    FLOOR(
                                        EXTRACT(
                                            EPOCH FROM (
                                                clock_timestamp()
                                                - (
                                                    MIN(received_at)
                                                    FILTER (
                                                        WHERE status = 'PENDING'
                                                    )
                                                )
                                            )
                                        )
                                    ),
                                    0
                                )::bigint AS oldest_pending,

                                COALESCE(
                                    SUM(
                                        GREATEST(attempts - 1, 0)
                                    ),
                                    0
                                )::bigint AS retries,

                                COUNT(*) FILTER (
                                    WHERE status IN (
                                        'SENT',
                                        'DEAD',
                                        'CANCELLED'
                                    )
                                    AND reported_at IS NULL
                                ) AS unreported,

                                COUNT(*) FILTER (
                                    WHERE status = 'PROCESSING'
                                    AND processing_until
                                        <= clock_timestamp()
                                ) AS expired_reservations

                            FROM notification_inbox
                            """);

            events.forEach(
                    (status, value) ->
                            value.set(
                                    counts.getOrDefault(
                                            status,
                                            0L
                                    )
                            )
            );

            oldestPending.set(
                    Math.max(
                            0L,
                            number(summary, "oldest_pending")
                    )
            );

            retries.set(
                    number(summary, "retries")
            );

            unreported.set(
                    number(summary, "unreported")
            );

            expiredReservations.set(
                    number(summary, "expired_reservations")
            );

            collectionTimestamp.set(
                    Instant.now().getEpochSecond()
            );

            collectionSuccess.set(1);

        } catch (RuntimeException exception) {

            collectionSuccess.set(0);

            LOGGER.warn(
                    "Inbox metrics collection failed: {}",
                    exception.getClass().getSimpleName()
            );
        }
    }

    private long number(
            Map<String, Object> values,
            String name
    ) {
        return ((Number) values.get(name)).longValue();
    }
}
