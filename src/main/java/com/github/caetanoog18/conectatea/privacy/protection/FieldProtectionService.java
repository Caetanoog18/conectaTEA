package com.github.caetanoog18.conectatea.privacy.protection;

import com.github.caetanoog18.conectatea.privacy.crypto.DataEncryptionService;
import com.github.caetanoog18.conectatea.privacy.crypto.DataLookupService;
import com.github.caetanoog18.conectatea.privacy.crypto.EncryptionContext;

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
public class FieldProtectionService {
    public static final UUID GLOBAL_SCOPE = new UUID(0L, 0L);

    private final DataEncryptionService encryption;
    private final DataLookupService lookup;

    public FieldProtectionService(DataEncryptionService encryption, DataLookupService lookup) {
        this.encryption = Objects.requireNonNull(encryption);
        this.lookup = Objects.requireNonNull(lookup);
    }

    public byte[] protectText(
            UUID institutionId,
            UUID recordId,
            ProtectedField field,
            String value
    ) {
        if (value == null) {
            return null;
        }

        return encryption.encrypt(
                value,
                context(institutionId, recordId, field)
        );
    }

    public String recoverText(
            UUID institutionId,
            UUID recordId,
            ProtectedField field,
            byte[] encrypted
    ) {
        if (encrypted == null) {
            return null;
        }

        return encryption.decrypt(
                encrypted,
                context(institutionId, recordId, field)
        );
    }

    public byte[] protectBytes(
            UUID institutionId,
            UUID recordId,
            ProtectedField field,
            byte[] value
    ) {
        if (value == null) {
            return null;
        }

        return encryption.encryptBytes(
                value,
                context(institutionId, recordId, field)
        );
    }

    public byte[] recoverBytes(
            UUID institutionId,
            UUID recordId,
            ProtectedField field,
            byte[] encrypted
    ) {
        if (encrypted == null) {
            return null;
        }

        return encryption.decryptBytes(
                encrypted,
                context(institutionId, recordId, field)
        );
    }

    public byte[] cpfIndex(
            UUID institutionId,
            String normalizedCpf
    ) {
        return lookup.cpfIndex(
                Objects.requireNonNull(institutionId),
                normalizedCpf
        );
    }

    public int activeKeyVersion() {
        return encryption.activeKeyVersion();
    }

    private EncryptionContext context(
            UUID institutionId,
            UUID recordId,
            ProtectedField field
    ) {
        return new EncryptionContext(
                Objects.requireNonNull(institutionId),
                Objects.requireNonNull(recordId),
                Objects.requireNonNull(field).identifier()
        );
    }
}