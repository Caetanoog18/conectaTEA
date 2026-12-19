package com.github.caetanoog18.conectatea.privacy.retention;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SessionRetentionServiceTest {
    private JdbcTemplate jdbc;
    private Clock clock;
    private SessionRetentionService service;

    @BeforeEach
    void setup() {

        jdbc = mock(JdbcTemplate.class);

        clock = Clock.fixed(
                Instant.parse("2026-12-19T12:00:00Z"),
                ZoneOffset.UTC
        );

        service = new SessionRetentionService(
                jdbc,
                clock,
                30
        );
    }

    @Test
    void shouldRejectZeroDays() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new SessionRetentionService(
                        jdbc,
                        clock,
                        0
                )
        );
    }

    @Test
    void shouldRejectNegativeDays() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new SessionRetentionService(
                        jdbc,
                        clock,
                        -1
                )
        );
    }

    @Test
    void shouldRejectExcessiveRetention() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new SessionRetentionService(
                        jdbc,
                        clock,
                        3651
                )
        );
    }

    @Test
    void shouldCountEligibleSessions() {

        when(jdbc.queryForObject(
                anyString(),
                eq(Long.class),
                any(Timestamp.class)
        )).thenReturn(5L);

        assertEquals(
                5L,
                service.countExpiredSessions()
        );
    }

    @Test
    void shouldHandleEmptyResult() {

        when(jdbc.queryForObject(
                anyString(),
                eq(Long.class),
                any(Timestamp.class)
        )).thenReturn(null);

        assertEquals(
                0L,
                service.countExpiredSessions()
        );
    }

    @Test
    void shouldReturnRemovedSessions() {

        when(jdbc.update(
                anyString(),
                any(Timestamp.class)
        )).thenReturn(7);

        assertEquals(
                7,
                service.purgeExpiredSessions()
        );
    }

    @Test
    void shouldCalculateThirtyDaysCutoff() {

        service.purgeExpiredSessions();

        Timestamp expected = Timestamp.from(
                clock.instant()
                        .minus(30, ChronoUnit.DAYS)
        );

        verify(jdbc).update(
                contains("expires_at <"),
                eq(expected)
        );
    }

    @Test
    void shouldLimitDeletionBatch() {

        service.purgeExpiredSessions();

        verify(jdbc).update(
                contains("LIMIT 1000"),
                any(Timestamp.class)
        );
    }
}