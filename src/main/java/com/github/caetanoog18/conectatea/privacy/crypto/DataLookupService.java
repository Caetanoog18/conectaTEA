package com.github.caetanoog18.conectatea.privacy.crypto;

import javax.crypto.Mac;
import javax.crypto.SecretKey;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Objects;
import java.util.UUID;

public final class DataLookupService {
    private static final String ALGORITHM = "HmacSHA256";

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

        String input = String.join(
                "|",
                "conectatea",
                "cpf",
                "v1",
                institutionId.toString(),
                normalizedCpf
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