package com.github.caetanoog18.conectatea.observability;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;

import java.sql.ResultSet;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OutboxMetricsTest {
    private JdbcTemplate database;
    private SimpleMeterRegistry registry;
    private OutboxMetrics metrics;

    @BeforeEach
    void setup() {
        database = mock(JdbcTemplate.class);
        registry = new SimpleMeterRegistry();
        metrics = new OutboxMetrics(database, registry);
    }

    @AfterEach
    void cleanup() {
        registry.close();
    }

    @Test
    void shouldRegisterAllStatuses() {

        assertThat(
                registry.find(
                        "conectatea.outbox.events"
                ).gauges()
        ).hasSize(5);
    }

    @Test
    void shouldStartWithZeroPendingEvents() {

        assertThat(
                registry.get(
                                "conectatea.outbox.events"
                        )
                        .tag("status", "PENDING")
                        .gauge()
                        .value()
        ).isZero();
    }

    @Test
    void shouldCollectDatabaseMetrics() throws Exception {
        ResultSet row = mock(ResultSet.class);

        when(row.getString("status")).thenReturn("PENDING");
        when(row.getLong("total")).thenReturn(15L);

        doAnswer(invocation -> {

            RowCallbackHandler handler = invocation.getArgument(1);

            handler.processRow(row);

            return null;

        }).when(database).query(
                anyString(),
                any(RowCallbackHandler.class)
        );

        when(database.queryForMap(anyString()))
                .thenReturn(
                        Map.of(
                                "oldest_pending", 20L,
                                "publish_retries", 3L
                        )
                );

        metrics.refresh();

        assertThat(
                registry.get(
                                "conectatea.outbox.events"
                        )
                        .tag("status", "PENDING")
                        .gauge()
                        .value()
        ).isEqualTo(15);

        assertThat(
                registry.get(
                                "conectatea.outbox.oldest.pending.seconds"
                        )
                        .gauge()
                        .value()
        ).isEqualTo(20);

        assertThat(
                registry.get(
                                "conectatea.outbox.publish.retries"
                        )
                        .gauge()
                        .value()
        ).isEqualTo(3);

        assertThat(
                registry.get(
                                "conectatea.outbox.collection.success"
                        )
                        .gauge()
                        .value()
        ).isEqualTo(1);
    }

    @Test
    void shouldHandleDatabaseFailure() {
        doThrow(new IllegalStateException())
                .when(database)
                .query(
                        anyString(),
                        any(RowCallbackHandler.class)
                );

        metrics.refresh();

        assertThat(
                registry.get(
                                "conectatea.outbox.collection.success"
                        )
                        .gauge()
                        .value()
        ).isZero();
    }

    @Test
    void shouldNotUseSensitiveLabels() {
        registry.getMeters().forEach(meter ->
                meter.getId().getTags().forEach(tag -> assertThat(tag.getKey()).isIn("status")));
    }
}