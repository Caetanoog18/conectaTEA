package com.github.caetanoog18.conectatea.student.infrastructure.cache;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.OptionalLong;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class StudentCountService {
    private static final String COUNT_QUERY = """
            SELECT COUNT(*)
            FROM students
            WHERE institution_id = ?
            """;

    private static final String VERSION_QUERY = """
            SELECT student_count_version
            FROM institutions
            WHERE id = ?
            """;

    private final JdbcTemplate database;
    private final ObjectProvider<StudentCountCache> cacheProvider;

    public StudentCountService(JdbcTemplate database, ObjectProvider<StudentCountCache> cacheProvider) {
        this.database = database;
        this.cacheProvider = cacheProvider;
    }

    public long count(UUID institutionId) {
        StudentCountCache cache = cacheProvider.getIfAvailable();

        if (cache == null) {
            return countFromDatabase(institutionId);
        }

        UUID version = database.queryForObject(VERSION_QUERY, UUID.class, institutionId);

        OptionalLong cachedCount = cache.find(institutionId, version);

        if (cachedCount.isPresent()) {
            return cachedCount.getAsLong();
        }

        long count = countFromDatabase(institutionId);

        cache.store(institutionId, version, count);

        return count;
    }

    private long countFromDatabase(UUID institutionId) {
        return database.queryForObject(
                COUNT_QUERY,
                Long.class,
                institutionId
        );
    }
}