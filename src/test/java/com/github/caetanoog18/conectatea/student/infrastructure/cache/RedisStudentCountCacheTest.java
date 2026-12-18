package com.github.caetanoog18.conectatea.student.infrastructure.cache;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisStudentCountCacheTest {
    private StringRedisTemplate redis;
    private ValueOperations<String, String> operations;
    private RedisStudentCountCache cache;

    private final UUID institutionId = UUID.randomUUID();
    private final UUID version = UUID.randomUUID();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        redis = mock(StringRedisTemplate.class);
        operations = mock(ValueOperations.class);

        when(redis.opsForValue()).thenReturn(operations);

        cache = new RedisStudentCountCache(redis);
    }

    @Test
    void shouldReturnCachedCount() {
        when(operations.get(key())).thenReturn("10000");

        assertThat(cache.find(institutionId, version))
                .hasValue(10000);
    }

    @Test
    void shouldReturnEmptyWhenKeyDoesNotExist() {
        when(operations.get(key())).thenReturn(null);

        assertThat(cache.find(institutionId, version))
                .isEmpty();
    }

    @Test
    void shouldIgnoreInvalidValues() {
        when(operations.get(key())).thenReturn("invalid");

        assertThat(cache.find(institutionId, version))
                .isEmpty();
    }

    @Test
    void shouldIgnoreNegativeValues() {
        when(operations.get(key())).thenReturn("-1");

        assertThat(cache.find(institutionId, version))
                .isEmpty();
    }

    @Test
    void shouldStoreCountWithExpiration() {
        cache.store(institutionId, version, 10000);

        verify(operations).set(
                key(),
                "10000",
                Duration.ofSeconds(60)
        );
    }

    @Test
    void shouldHandleRedisReadFailure() {
        when(operations.get(key()))
                .thenThrow(new RedisConnectionFailureException("Unavailable"));

        assertThat(cache.find(institutionId, version))
                .isEmpty();
    }

    @Test
    void shouldHandleRedisWriteFailure() {
        doThrow(new RedisConnectionFailureException("Unavailable"))
                .when(operations)
                .set(key(), "10000", Duration.ofSeconds(60));

        assertThatCode(() -> cache.store(institutionId, version, 10000))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldSeparateInstitutions() {
        UUID secondInstitution = UUID.randomUUID();

        cache.store(institutionId, version, 100);
        cache.store(secondInstitution, version, 200);

        verify(operations).set(
                key(),
                "100",
                Duration.ofSeconds(60)
        );

        verify(operations).set(
                "conectatea:v1:schools:%s:students:count:%s".formatted(secondInstitution, version),
                "200",
                Duration.ofSeconds(60)
        );
    }

    private String key() {
        return "conectatea:v1:schools:%s:students:count:%s".formatted(institutionId, version);
    }
}