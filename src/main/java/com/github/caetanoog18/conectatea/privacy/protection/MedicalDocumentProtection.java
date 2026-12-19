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
public class MedicalDocumentProtection {
    private final FieldProtectionService protection;

    public MedicalDocumentProtection(FieldProtectionService protection) {
        this.protection = protection;
    }

    public byte[] encryptTitle(
            UUID institutionId,
            UUID documentId,
            String title
    ) {
        return protection.protectText(
                institutionId,
                documentId,
                ProtectedField.MEDICAL_DOCUMENT_TITLE,
                Objects.requireNonNull(title)
        );
    }

    public String decryptTitle(
            UUID institutionId,
            UUID documentId,
            byte[] encryptedTitle
    ) {
        return protection.recoverText(
                institutionId,
                documentId,
                ProtectedField.MEDICAL_DOCUMENT_TITLE,
                Objects.requireNonNull(encryptedTitle)
        );
    }

    public byte[] encryptContent(
            UUID institutionId,
            UUID documentId,
            byte[] content
    ) {
        return protection.protectBytes(
                institutionId,
                documentId,
                ProtectedField.MEDICAL_DOCUMENT_CONTENT,
                Objects.requireNonNull(content)
        );
    }

    public byte[] decryptContent(
            UUID institutionId,
            UUID documentId,
            byte[] encryptedContent,
            long expectedSize
    ) {
        byte[] content = protection.recoverBytes(
                institutionId,
                documentId,
                ProtectedField.MEDICAL_DOCUMENT_CONTENT,
                Objects.requireNonNull(encryptedContent)
        );

        if (content.length != expectedSize) {
            throw new IllegalStateException("Recovered document size mismatch");
        }

        return content;
    }
}