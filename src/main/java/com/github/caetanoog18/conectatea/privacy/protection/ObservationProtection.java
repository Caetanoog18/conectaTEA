package com.github.caetanoog18.conectatea.privacy.protection;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.UUID;

@Service
@ConditionalOnProperty(
        prefix = "app.privacy",
        name = "enabled",
        havingValue = "true"
)
public class ObservationProtection {
    private final FieldProtectionService protection;

    public ObservationProtection(FieldProtectionService protection) {
        this.protection = protection;
    }

    public byte[] encryptTitle(
            UUID institutionId,
            UUID observationId,
            String title
    ) {
        return protection.protectText(
                institutionId,
                observationId,
                ProtectedField.OBSERVATION_TITLE,
                Objects.requireNonNull(title)
        );
    }

    public String decryptTitle(
            UUID institutionId,
            UUID observationId,
            byte[] encryptedTitle
    ) {
        return protection.recoverText(
                institutionId,
                observationId,
                ProtectedField.OBSERVATION_TITLE,
                Objects.requireNonNull(encryptedTitle)
        );
    }

    public byte[] encryptContent(
            UUID institutionId,
            UUID observationId,
            String content
    ) {
        return protection.protectText(
                institutionId,
                observationId,
                ProtectedField.OBSERVATION_CONTENT,
                Objects.requireNonNull(content)
        );
    }

    public String decryptContent(
            UUID institutionId,
            UUID observationId,
            byte[] encryptedContent
    ) {
        return protection.recoverText(
                institutionId,
                observationId,
                ProtectedField.OBSERVATION_CONTENT,
                Objects.requireNonNull(encryptedContent)
        );
    }
}