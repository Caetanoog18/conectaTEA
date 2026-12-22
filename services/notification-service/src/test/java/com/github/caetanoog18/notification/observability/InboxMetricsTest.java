package com.github.caetanoog18.notification.observability;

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

class InboxMetricsTest {
    private JdbcTemplate database;
    private SimpleMeterRegistry registry;
    private InboxMetrics metrics;

    @BeforeEach
    void setup() {
        database = mock(JdbcTemplate.class);
        registry = new SimpleMeterRegistry();
        metrics = new InboxMetrics(database, registry);
    }

    @AfterEach
    void cleanup() {
        registry.close();
    }

    @Test
    void shouldRegisterAllStatuses() {
        assertThat(
                registry.find("conectatea.inbox.events").gauges()
        ).hasSize(5);
    }

    @Test
    void shouldStartWithoutUnreportedResults() {
        assertThat(
                registry.get("conectatea.inbox.unreported")
                        .gauge()
                        .value()
        ).isZero();
    }

    @Test
    void shouldCollectInboxMetrics() throws Exception {
        ResultSet row = mock(ResultSet.class);

        when(row.getString("status")).thenReturn("SENT");
        when(row.getLong("total")).thenReturn(100L);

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
                                "oldest_pending", 25L,
                                "retries", 4L,
                                "unreported", 2L,
                                "expired_reservations", 1L
                        )
                );

        metrics.refresh();

        assertThat(
                registry.get("conectatea.inbox.events")
                        .tag("status", "SENT")
                        .gauge()
                        .value()
        ).isEqualTo(100);

        assertThat(
                registry.get("conectatea.inbox.retries")
                        .gauge()
                        .value()
        ).isEqualTo(4);

        assertThat(
                registry.get("conectatea.inbox.unreported")
                        .gauge()
                        .value()
        ).isEqualTo(2);

        assertThat(
                registry.get("conectatea.inbox.expired.reservations")
                        .gauge()
                        .value()
        ).isEqualTo(1);

        assertThat(
                registry.get("conectatea.inbox.collection.success")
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
                registry.get("conectatea.inbox.collection.success")
                        .gauge()
                        .value()
        ).isZero();
    }

    @Test
    void shouldNotUseSensitiveLabels() {
        registry.getMeters().forEach(meter -> meter.getId().getTags().forEach(tag -> assertThat(tag.getKey())
                .isIn("status")));
    }
}