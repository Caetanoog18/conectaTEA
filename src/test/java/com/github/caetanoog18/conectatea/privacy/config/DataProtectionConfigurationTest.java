package com.github.caetanoog18.conectatea.privacy.config;

import com.github.caetanoog18.conectatea.privacy.crypto.EncryptionContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DataProtectionConfigurationTest {
    @TempDir
    Path directory;

    private final DataProtectionConfiguration configuration =
            new DataProtectionConfiguration();

    @Test
    void shouldLoadIndependentKeys() throws Exception {
        Path encryption = createKey("encryption", 32);

        Path lookup = createKey("lookup", 32);

        var keys = configuration.protectionKeys(
                encryption.toString(),
                lookup.toString()
        );

        assertThat(keys.encryptionKey().getAlgorithm())
                .isEqualTo("AES");

        assertThat(keys.lookupKey().getAlgorithm())
                .isEqualTo("HmacSHA256");
    }

    @Test
    void shouldRejectMissingEncryptionKey()
            throws Exception {

        Path lookup = createKey("lookup", 32);

        assertThatThrownBy(
                () -> configuration.protectionKeys(
                        directory.resolve("missing").toString(),
                        lookup.toString()
                )
        ).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRejectMissingLookupKey()
            throws Exception {

        Path encryption = createKey("encryption", 32);

        assertThatThrownBy(
                () -> configuration.protectionKeys(
                        encryption.toString(),
                        directory.resolve("missing").toString()
                )
        ).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRejectShortKey() throws Exception {
        Path encryption = createKey("encryption", 16);

        Path lookup = createKey("lookup", 32);

        assertThatThrownBy(
                () -> configuration.protectionKeys(
                        encryption.toString(),
                        lookup.toString()
                )
        ).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRejectIdenticalKeys() throws Exception {
        Path key = createKey("shared", 32);

        assertThatThrownBy(
                () -> configuration.protectionKeys(
                        key.toString(),
                        key.toString()
                )
        ).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRejectInvalidBase64() throws Exception {
        Path encryption = directory.resolve("invalid");

        Files.writeString(
                encryption,
                "invalid-base64-!!!"
        );

        Path lookup = createKey("lookup", 32);

        assertThatThrownBy(
                () -> configuration.protectionKeys(
                        encryption.toString(),
                        lookup.toString()
                )
        ).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void shouldRecoverDataAfterReloadingKeys() throws Exception {
        Path encryption = createKey("encryption", 32);
        Path lookup = createKey("lookup", 32);

        var firstKeys = configuration.protectionKeys(
                encryption.toString(),
                lookup.toString()
        );

        var firstService =
                configuration.dataEncryptionService(
                        firstKeys
                );

        var context = new EncryptionContext(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "observations.content"
        );

        byte[] encrypted = firstService.encrypt(
                "Registro fictício de acompanhamento.",
                context
        );

        var secondKeys = configuration.protectionKeys(
                encryption.toString(),
                lookup.toString()
        );

        var secondService =
                configuration.dataEncryptionService(
                        secondKeys
                );

        assertThat(
                secondService.decrypt(
                        encrypted,
                        context
                )
        ).isEqualTo(
                "Registro fictício de acompanhamento."
        );
    }

    @Test
    void shouldRedactKeyRepresentation() throws Exception {
        Path encryption = createKey("encryption", 32);
        Path lookup = createKey("lookup", 32);

        var keys = configuration.protectionKeys(
                encryption.toString(),
                lookup.toString()
        );

        assertThat(keys.toString())
                .isEqualTo("ProtectionKeys[REDACTED]");
    }

    private Path createKey(String name, int size) throws Exception {
        byte[] bytes = new byte[size];

        new SecureRandom().nextBytes(bytes);

        Path file = directory.resolve(name);

        Files.writeString(
                file,
                Base64.getEncoder()
                        .encodeToString(bytes)
        );

        return file;
    }
}