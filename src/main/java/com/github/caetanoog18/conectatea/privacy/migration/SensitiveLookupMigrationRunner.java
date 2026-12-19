package com.github.caetanoog18.conectatea.privacy.migration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(20)
@ConditionalOnProperty(
        prefix = "app.privacy.lookup-migration",
        name = "enabled",
        havingValue = "true"
)
public class SensitiveLookupMigrationRunner implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(SensitiveLookupMigrationRunner.class);

    private final SensitiveLookupMigrationService migration;

    public SensitiveLookupMigrationRunner(SensitiveLookupMigrationService migration) {
        this.migration = migration;
    }

    @Override
    public void run(ApplicationArguments args) {
        long processed = migration.migrate();

        log.info("Sensitive lookup migration completed. Records={}", processed);
    }
}