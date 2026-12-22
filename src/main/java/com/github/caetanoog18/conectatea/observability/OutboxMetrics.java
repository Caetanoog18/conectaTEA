package com.github.caetanoog18.conectatea.observability;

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
public class OutboxMetrics {
    private static final Logger LOGGER = LoggerFactory.getLogger(OutboxMetrics.class);
    private static final List<String> STATUSES = List.of(
            "PENDING",
            "SENT",
            "DEAD_PENDING",
            "DEAD",
            "CANCELLED"
    );

    private final JdbcTemplate database;
    private final Map<String, AtomicLong> events = new LinkedHashMap<>();
    private final AtomicLong oldestPending = new AtomicLong();
    private final AtomicLong publishRetries = new AtomicLong();
    private final AtomicLong collectionSuccess = new AtomicLong();
    private final AtomicLong collectionTimestamp = new AtomicLong();

    public OutboxMetrics(JdbcTemplate database, MeterRegistry registry) {
        this.database = database;

        for (String status : STATUSES) {

            AtomicLong value = new AtomicLong();

            events.put(status, value);

            Gauge.builder(
                            "conectatea.outbox.events",
                            value,
                            AtomicLong::doubleValue
                    )
                    .tag("status", status)
                    .description("Outbox events by status")
                    .register(registry);
        }

        register(
                registry,
                "conectatea.outbox.oldest.pending.seconds",
                oldestPending
        );

        register(
                registry,
                "conectatea.outbox.publish.retries",
                publishRetries
        );

        register(
                registry,
                "conectatea.outbox.collection.success",
                collectionSuccess
        );

        register(
                registry,
                "conectatea.outbox.collection.timestamp.seconds",
                collectionTimestamp
        );
    }

    private void register(MeterRegistry registry, String name, AtomicLong value) {
        Gauge.builder(
                        name,
                        value,
                        AtomicLong::doubleValue
                )
                .register(registry);
    }

    @Scheduled(
            scheduler = "observabilityScheduler",
            fixedDelayString = "${app.observability.refresh-ms:5000}",
            initialDelay = 3000
    )
    public void refresh() {
        try {
            Map<String, Long> counts = new LinkedHashMap<>();

            database.query("""
                    SELECT
                        status,
                        COUNT(*) AS total
                    FROM invitation_outbox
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
                                                - MIN(created_at)
                                                FILTER (
                                                    WHERE status = 'PENDING'
                                                )
                                            )
                                        )
                                    ),
                                    0
                                )::bigint AS oldest_pending,
                                COALESCE(
                                    SUM(
                                        GREATEST(
                                            publish_attempts - 1,
                                            0
                                        )
                                    ),
                                    0
                                )::bigint AS publish_retries
                            FROM invitation_outbox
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
                            0,
                            ((Number) summary.get(
                                    "oldest_pending"
                            )).longValue()
                    )
            );

            publishRetries.set(
                    ((Number) summary.get(
                            "publish_retries"
                    )).longValue()
            );

            collectionTimestamp.set(Instant.now().getEpochSecond());
            collectionSuccess.set(1);

        } catch (RuntimeException exception) {

            collectionSuccess.set(0);

            LOGGER.warn("Outbox metrics collection failed: {}", exception.getClass().getSimpleName());
        }
    }
}