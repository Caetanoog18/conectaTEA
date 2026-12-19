package com.github.caetanoog18.conectatea.privacy.migration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        prefix = "app.privacy.migration",
        name = "enabled",
        havingValue = "true"
)
public class ProtectedDataMigrationRunner implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(ProtectedDataMigrationRunner.class);

    private final ProtectedDataMigrationService migration;

    public ProtectedDataMigrationRunner(ProtectedDataMigrationService migration) {
        this.migration = migration;
    }

    @Override
    public void run(ApplicationArguments args) {

        log.info("Starting protected data migration");

        long processed = migration.migrate();

        log.info("Protected data migration completed. Records={}", processed);
    }
}