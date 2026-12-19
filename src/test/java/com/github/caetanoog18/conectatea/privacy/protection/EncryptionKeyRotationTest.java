package com.github.caetanoog18.conectatea.privacy.protection;

import com.github.caetanoog18.conectatea.privacy.crypto.DataEncryptionService;
import com.github.caetanoog18.conectatea.privacy.crypto.DataProtectionException;
import com.github.caetanoog18.conectatea.privacy.crypto.EncryptionContext;

import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import java.security.SecureRandom;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EncryptionKeyRotationTest {
    @Test
    void shouldReadOldDataAfterRotation() {
        SecretKey first = key();
        SecretKey second = key();

        var oldService = new DataEncryptionService(
                Map.of(1, first),
                1
        );

        var rotatedService = new DataEncryptionService(
                Map.of(
                        1, first,
                        2, second
                ),
                2
        );

        var context = context();

        byte[] encrypted = oldService.encrypt(
                "Registro anterior",
                context
        );

        assertEquals(
                "Registro anterior",
                rotatedService.decrypt(
                        encrypted,
                        context
                )
        );
    }

    @Test
    void shouldUseNewKeyForNewData() {

        SecretKey first = key();

        SecretKey second = key();

        var service = new DataEncryptionService(
                Map.of(
                        1, first,
                        2, second
                ),
                2
        );

        var secondOnly = new DataEncryptionService(
                Map.of(2, second),
                2
        );

        var context = context();

        byte[] encrypted = service.encrypt(
                "Novo registro",
                context
        );

        assertEquals(
                "Novo registro",
                secondOnly.decrypt(encrypted, context)
        );
    }

    @Test
    void shouldRejectDataWithoutRequiredKey() {

        var firstService = new DataEncryptionService(
                Map.of(1, key()),
                1
        );

        var secondService = new DataEncryptionService(
                Map.of(2, key()),
                2
        );

        var context = context();

        byte[] encrypted = firstService.encrypt(
                "Registro protegido",
                context
        );

        assertThrows(
                DataProtectionException.class,
                () -> secondService.decrypt(
                        encrypted,
                        context
                )
        );
    }

    private SecretKey key() {
        byte[] bytes = new byte[32];

        new SecureRandom().nextBytes(bytes);

        return new SecretKeySpec(bytes, "AES");
    }

    private EncryptionContext context() {

        return new EncryptionContext(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "observations.content"
        );
    }
}