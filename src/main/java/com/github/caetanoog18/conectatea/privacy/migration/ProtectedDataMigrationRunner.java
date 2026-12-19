package com.github.caetanoog18.conectatea.privacy.migration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ConditionalOnProperty(
        prefix = "app.privacy.migration",
        name = "enabled",
        havingValue = "true"
)
public class ProtectedDataMigrationRunner
        implements ApplicationRunner {

    private static final Logger log =
            LoggerFactory.getLogger(
                    ProtectedDataMigrationRunner.class
            );

    private final ProtectedDataMigrationService migration;

    private final JdbcTemplate jdbc;

    public ProtectedDataMigrationRunner(
            ProtectedDataMigrationService migration,
            JdbcTemplate jdbc
    ) {
        this.migration = migration;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {

        jdbc.execute("""
                LOCK TABLE data_protection_migrations
                IN EXCLUSIVE MODE
                """);

        Boolean completed = jdbc.queryForObject("""
                SELECT EXISTS (
                    SELECT 1
                    FROM data_protection_migrations
                    WHERE operation = 'ENCRYPT_LEGACY_DATA'
                      AND completed_at IS NOT NULL
                )
                """,
                Boolean.class
        );

        if (Boolean.TRUE.equals(completed)) {

            log.info(
                    "Protected data migration already completed"
            );

            return;
        }

        log.info(
                "Starting protected data migration"
        );

        long processed = migration.migrate();

        log.info(
                "Protected data migration completed. Records={}",
                processed
        );
    }
}