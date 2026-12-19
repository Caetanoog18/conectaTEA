package com.github.caetanoog18.conectatea.privacy.config;

import com.github.caetanoog18.conectatea.privacy.crypto.DataEncryptionService;
import com.github.caetanoog18.conectatea.privacy.crypto.DataLookupService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(
        prefix = "app.privacy",
        name = "enabled",
        havingValue = "true"
)
public class DataProtectionConfiguration {
    @Value("${app.privacy.active-key-version:1}")
    private int activeKeyVersion = 1;

    @Value("${app.privacy.encryption-key-v2-file:}")
    private String encryptionKeyV2File = "";

    @Bean
    public ProtectionKeys protectionKeys(
            @Value("${app.privacy.encryption-key-file}")
            String encryptionKeyFile,

            @Value("${app.privacy.lookup-key-file}")
            String lookupKeyFile
    ) {

        byte[] encryptionKey = readKey(Path.of(encryptionKeyFile));

        byte[] lookupKey = null;

        try {

            lookupKey = readKey(
                    Path.of(lookupKeyFile)
            );

            if (MessageDigest.isEqual(encryptionKey, lookupKey)) {
                throw new IllegalStateException("Encryption and lookup keys must be different");
            }

            return new ProtectionKeys(
                    new SecretKeySpec(
                            encryptionKey,
                            "AES"
                    ),
                    new SecretKeySpec(
                            lookupKey,
                            "HmacSHA256"
                    )
            );

        } finally {

            Arrays.fill(encryptionKey, (byte) 0);

            if (lookupKey != null) {
                Arrays.fill(lookupKey, (byte) 0);
            }
        }
    }

    @Bean
    public DataEncryptionService dataEncryptionService(
            ProtectionKeys keys
    ) {

        Map<Integer, SecretKey> versions =
                new HashMap<>();

        versions.put(
                1,
                keys.encryptionKey()
        );

        if (encryptionKeyV2File != null
                && !encryptionKeyV2File.isBlank()) {

            byte[] second = readKey(
                    Path.of(encryptionKeyV2File)
            );

            try {

                if (MessageDigest.isEqual(
                        second,
                        keys.encryptionKey().getEncoded()
                )) {
                    throw new IllegalStateException(
                            "Encryption key versions must be different"
                    );
                }

                if (MessageDigest.isEqual(
                        second,
                        keys.lookupKey().getEncoded()
                )) {
                    throw new IllegalStateException(
                            "Encryption and lookup keys must be different"
                    );
                }

                versions.put(
                        2,
                        new SecretKeySpec(
                                second,
                                "AES"
                        )
                );

            } finally {

                Arrays.fill(second, (byte) 0);
            }
        }

        return new DataEncryptionService(
                Map.copyOf(versions),
                activeKeyVersion
        );
    }

    @Bean
    public DataLookupService dataLookupService(
            ProtectionKeys keys
    ) {
        return new DataLookupService(
                keys.lookupKey()
        );
    }

    private static byte[] readKey(Path path) {

        try {

            if (!Files.isRegularFile(path) || !Files.isReadable(path) || Files.size(path) > 256) {
                throw new IllegalStateException("Invalid cryptographic key file");
            }

            String encoded = Files.readString(
                    path,
                    StandardCharsets.US_ASCII
            ).strip();

            byte[] decoded = Base64.getDecoder()
                    .decode(encoded);

            if (decoded.length != 32) {

                Arrays.fill(decoded, (byte) 0);

                throw new IllegalStateException("Cryptographic key must contain 256 bits");
            }

            return decoded;

        } catch (IOException | IllegalArgumentException exception) {

            throw new IllegalStateException(
                    "Unable to load cryptographic key"
            );
        }
    }

    public record ProtectionKeys(SecretKey encryptionKey, SecretKey lookupKey) {

        @Override
        public String toString() {
            return "ProtectionKeys[REDACTED]";
        }
    }
}