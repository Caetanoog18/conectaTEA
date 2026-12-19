package com.github.caetanoog18.conectatea.privacy.crypto;

import javax.crypto.Mac;
import javax.crypto.SecretKey;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public final class DataLookupService {
    private static final String ALGORITHM = "HmacSHA256";
    private static final UUID GLOBAL_SCOPE = new UUID(0L, 0L);
    private final SecretKey key;

    public DataLookupService(SecretKey key) {

        Objects.requireNonNull(key);

        if (!ALGORITHM.equalsIgnoreCase(key.getAlgorithm())
                || key.getEncoded() == null
                || key.getEncoded().length != 32) {

            throw new IllegalArgumentException(
                    "Invalid lookup key"
            );
        }

        this.key = key;
    }

    public byte[] cpfIndex(
            UUID institutionId,
            String normalizedCpf
    ) {
        Objects.requireNonNull(institutionId);
        Objects.requireNonNull(normalizedCpf);

        if (!normalizedCpf.matches("[0-9]{11}")) {
            throw new IllegalArgumentException(
                    "CPF must be normalized"
            );
        }

        return index(
                institutionId,
                "cpf",
                normalizedCpf
        );
    }

    public byte[] emailIndex(String email) {

        Objects.requireNonNull(email);

        String normalized = email
                .trim()
                .toLowerCase(Locale.ROOT);

        if (normalized.isBlank()) {
            throw new IllegalArgumentException(
                    "Email is required"
            );
        }

        return index(
                GLOBAL_SCOPE,
                "email",
                normalized
        );
    }

    public byte[] enrollmentIndex(
            UUID institutionId,
            String enrollmentNumber
    ) {
        Objects.requireNonNull(institutionId);
        Objects.requireNonNull(enrollmentNumber);

        String normalized = enrollmentNumber
                .trim()
                .toUpperCase(Locale.ROOT);

        if (normalized.isBlank()) {
            throw new IllegalArgumentException(
                    "Enrollment number is required"
            );
        }

        return index(
                institutionId,
                "enrollment",
                normalized
        );
    }

    private byte[] index(
            UUID institutionId,
            String field,
            String normalizedValue
    ) {
        String input = String.join(
                "|",
                "conectatea",
                field,
                "v1",
                institutionId.toString(),
                normalizedValue
        );

        try {

            Mac mac = Mac.getInstance(ALGORITHM);

            mac.init(key);

            return mac.doFinal(input.getBytes(StandardCharsets.UTF_8));

        } catch (GeneralSecurityException exception) {

            throw new DataProtectionException("Unable to generate lookup index", exception);
        }
    }
}