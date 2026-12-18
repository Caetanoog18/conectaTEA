package com.github.caetanoog18.conectatea.student.infrastructure.cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.OptionalLong;
import java.util.UUID;

@Component
@ConditionalOnProperty(
        name = "app.student-count-cache.enabled",
        havingValue = "true"
)
public class RedisStudentCountCache implements StudentCountCache {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(RedisStudentCountCache.class);

    private static final Duration EXPIRATION = Duration.ofSeconds(60);

    private static final String KEY_FORMAT =
            "conectatea:v1:schools:%s:students:count:%s";

    private final StringRedisTemplate redis;

    public RedisStudentCountCache(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public OptionalLong find(UUID institutionId, UUID version) {
        try {
            String value = redis.opsForValue()
                    .get(key(institutionId, version));

            if (value == null) {
                return OptionalLong.empty();
            }

            long count = Long.parseLong(value);

            if (count < 0) {
                return OptionalLong.empty();
            }

            return OptionalLong.of(count);
        } catch (DataAccessException | NumberFormatException exception) {
            LOGGER.warn(
                    "Student count cache read failed: {}",
                    exception.getClass().getSimpleName()
            );

            return OptionalLong.empty();
        }
    }

    @Override
    public void store(UUID institutionId, UUID version, long count) {
        try {
            redis.opsForValue().set(
                    key(institutionId, version),
                    Long.toString(count),
                    EXPIRATION
            );
        } catch (DataAccessException exception) {
            LOGGER.warn(
                    "Student count cache write failed: {}",
                    exception.getClass().getSimpleName()
            );
        }
    }

    private String key(UUID institutionId, UUID version) {
        return KEY_FORMAT.formatted(institutionId, version);
    }
}