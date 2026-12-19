package com.github.caetanoog18.conectatea.privacy.config;

import com.github.caetanoog18.conectatea.privacy.crypto.EncryptionContext;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EncryptionKeyRingTest {
    @TempDir
    Path directory;

    @Test
    void shouldLoadFirstVersion() throws IOException {

        Path first = createKey("v1");

        var service = EncryptionKeyRing.load(
                Map.of(1, first),
                1
        );

        assertEquals(
                1,
                service.activeKeyVersion()
        );
    }

    @Test
    void shouldLoadSecondVersion() throws IOException {

        Path first = createKey("v1");

        Path second = createKey("v2");

        var service = EncryptionKeyRing.load(
                Map.of(
                        1, first,
                        2, second
                ),
                2
        );

        assertEquals(
                2,
                service.activeKeyVersion()
        );
    }

    @Test
    void shouldRecoverOldRecords() throws IOException {

        Path first = createKey("v1");

        Path second = createKey("v2");

        var oldService = EncryptionKeyRing.load(
                Map.of(1, first),
                1
        );

        var newService = EncryptionKeyRing.load(
                Map.of(
                        1, first,
                        2, second
                ),
                2
        );

        var context = new EncryptionContext(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "observations.content"
        );

        String original = "Registro protegido";

        byte[] encrypted = oldService.encrypt(
                original,
                context
        );

        assertEquals(
                original,
                newService.decrypt(encrypted, context)
        );
    }

    @Test
    void shouldRejectDuplicatedKeys() throws IOException {

        Path first = createKey("v1");

        assertThrows(
                IllegalArgumentException.class,
                () -> EncryptionKeyRing.load(
                        Map.of(
                                1, first,
                                2, first
                        ),
                        2
                )
        );
    }

    @Test
    void shouldRejectMissingFile() {

        assertThrows(
                IllegalStateException.class,
                () -> EncryptionKeyRing.load(
                        Map.of(
                                1,
                                directory.resolve("missing")
                        ),
                        1
                )
        );
    }

    @Test
    void shouldRejectUnavailableActiveVersion()
            throws IOException {

        Path first = createKey("v1");

        assertThrows(
                IllegalArgumentException.class,
                () -> EncryptionKeyRing.load(
                        Map.of(1, first),
                        2
                )
        );
    }

    @Test
    void shouldRejectInvalidKeyLength()
            throws IOException {

        Path file = directory.resolve("invalid");

        Files.writeString(
                file,
                Base64.getEncoder()
                        .encodeToString(new byte[16])
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> EncryptionKeyRing.load(
                        Map.of(1, file),
                        1
                )
        );
    }

    private Path createKey(String filename) throws IOException {
        byte[] bytes = new byte[32];

        new SecureRandom().nextBytes(bytes);

        Path file = directory.resolve(filename);

        Files.writeString(
                file,
                Base64.getEncoder()
                        .encodeToString(bytes)
        );

        return file;
    }
}