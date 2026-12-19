package com.github.caetanoog18.conectatea.privacy.verification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(30)
@ConditionalOnProperty(
        prefix = "app.privacy.verification",
        name = "enabled",
        havingValue = "true"
)
public class ProtectedStorageVerificationRunner implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(ProtectedStorageVerificationRunner.class);

    private final ProtectedStorageVerificationService verification;

    public ProtectedStorageVerificationRunner(ProtectedStorageVerificationService verification) {
        this.verification = verification;
    }

    @Override
    public void run(ApplicationArguments args) {
        log.info("Starting protected storage verification");

        long verified = verification.verify();

        log.info("Protected storage verification completed. Records={}", verified);
    }
}