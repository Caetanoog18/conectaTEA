package com.github.caetanoog18.conectatea.student.infrastructure.cache;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.OptionalLong;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StudentCountServiceTest {
    private JdbcTemplate database;
    private StudentCountCache cache;
    private ObjectProvider<StudentCountCache> provider;
    private StudentCountService service;

    private final UUID institutionId = UUID.randomUUID();
    private final UUID version = UUID.randomUUID();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        database = mock(JdbcTemplate.class);
        cache = mock(StudentCountCache.class);
        provider = mock(ObjectProvider.class);

        when(provider.getIfAvailable()).thenReturn(cache);

        when(database.queryForObject(
                contains("student_count_version"),
                eq(UUID.class),
                eq(institutionId)
        )).thenReturn(version);

        service = new StudentCountService(database, provider);
    }

    @Test
    void shouldUseCachedCount() {
        when(cache.find(institutionId, version))
                .thenReturn(OptionalLong.of(10000));

        assertThat(service.count(institutionId)).isEqualTo(10000);

        verify(database, never()).queryForObject(
                contains("COUNT(*)"),
                eq(Long.class),
                eq(institutionId)
        );
    }

    @Test
    void shouldLoadMissingCountFromDatabase() {
        when(cache.find(institutionId, version))
                .thenReturn(OptionalLong.empty());

        when(database.queryForObject(
                contains("COUNT(*)"),
                eq(Long.class),
                eq(institutionId)
        )).thenReturn(10000L);

        assertThat(service.count(institutionId)).isEqualTo(10000);

        verify(cache).store(institutionId, version, 10000);
    }

    @Test
    void shouldWorkWithDisabledCache() {
        when(provider.getIfAvailable()).thenReturn(null);

        when(database.queryForObject(
                contains("COUNT(*)"),
                eq(Long.class),
                eq(institutionId)
        )).thenReturn(10000L);

        assertThat(service.count(institutionId)).isEqualTo(10000);

        verify(database, never()).queryForObject(
                contains("student_count_version"),
                eq(UUID.class),
                eq(institutionId)
        );
    }

    @Test
    void shouldUseNewVersionAfterRegistration() {
        UUID newVersion = UUID.randomUUID();

        when(database.queryForObject(
                contains("student_count_version"),
                eq(UUID.class),
                eq(institutionId)
        )).thenReturn(version, newVersion);

        when(cache.find(institutionId, version))
                .thenReturn(OptionalLong.of(10000));

        when(cache.find(institutionId, newVersion))
                .thenReturn(OptionalLong.empty());

        when(database.queryForObject(
                contains("COUNT(*)"),
                eq(Long.class),
                eq(institutionId)
        )).thenReturn(10001L);

        assertThat(service.count(institutionId)).isEqualTo(10000);
        assertThat(service.count(institutionId)).isEqualTo(10001);

        verify(cache).store(institutionId, newVersion, 10001);
    }
}