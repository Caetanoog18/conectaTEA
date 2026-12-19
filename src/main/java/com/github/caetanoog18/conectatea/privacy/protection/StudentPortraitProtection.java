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
public class StudentPortraitProtection {
    private final FieldProtectionService protection;

    public StudentPortraitProtection(FieldProtectionService protection) {
        this.protection = protection;
    }

    public byte[] encrypt(
            UUID institutionId,
            UUID studentId,
            byte[] photo
    ) {
        return protection.protectBytes(
                institutionId,
                studentId,
                ProtectedField.STUDENT_PORTRAIT,
                Objects.requireNonNull(photo)
        );
    }

    public byte[] decrypt(UUID institutionId, UUID studentId, byte[] encryptedPhoto) {
        return protection.recoverBytes(
                institutionId,
                studentId,
                ProtectedField.STUDENT_PORTRAIT,
                Objects.requireNonNull(encryptedPhoto)
        );
    }
}