package com.github.caetanoog18.conectatea.privacy.crypto;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

public record EncryptionContext(UUID institutionId, UUID recordId, String field) {
    public EncryptionContext {
        Objects.requireNonNull(institutionId, "Institution is required");

        Objects.requireNonNull(recordId, "Record is required");

        Objects.requireNonNull(field, "Field is required");

        if (!field.matches("[a-zA-Z0-9_.-]{1,100}")) {
            throw new IllegalArgumentException(
                    "Invalid encryption field"
            );
        }
    }

    byte[] associatedData(int keyVersion) {
        String value = String.join(
                "|",
                "conectatea",
                "v1",
                Integer.toString(keyVersion),
                institutionId.toString(),
                recordId.toString(),
                field
        );

        return value.getBytes(StandardCharsets.UTF_8);
    }
}