package com.github.caetanoog18.conectatea.privacy.protection;

import com.github.caetanoog18.conectatea.privacy.crypto.DataEncryptionService;
import com.github.caetanoog18.conectatea.privacy.crypto.DataLookupService;
import com.github.caetanoog18.conectatea.privacy.crypto.DataProtectionException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.spec.SecretKeySpec;

import java.security.SecureRandom;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class StudentPortraitProtectionTest {
    private StudentPortraitProtection protection;
    private UUID institutionId;
    private UUID studentId;
    private byte[] photo;

    @BeforeEach
    void setup() {

        var random = new SecureRandom();

        byte[] encryptionKey = new byte[32];
        byte[] lookupKey = new byte[32];

        random.nextBytes(encryptionKey);
        random.nextBytes(lookupKey);

        var encryption = new DataEncryptionService(
                Map.of(
                        1,
                        new SecretKeySpec(
                                encryptionKey,
                                "AES"
                        )
                ),
                1
        );

        var lookup = new DataLookupService(
                new SecretKeySpec(
                        lookupKey,
                        "HmacSHA256"
                )
        );

        protection = new StudentPortraitProtection(
                new FieldProtectionService(
                        encryption,
                        lookup
                )
        );

        institutionId = UUID.randomUUID();

        studentId = UUID.randomUUID();

        photo = new byte[16384];

        random.nextBytes(photo);
    }

    @Test
    void shouldRecoverOriginalPhoto() {

        byte[] encrypted = protection.encrypt(
                institutionId,
                studentId,
                photo
        );

        assertArrayEquals(
                photo,
                protection.decrypt(
                        institutionId,
                        studentId,
                        encrypted
                )
        );
    }

    @Test
    void shouldRejectAnotherStudent() {

        byte[] encrypted = protection.encrypt(
                institutionId,
                studentId,
                photo
        );

        assertThrows(
                DataProtectionException.class,
                () -> protection.decrypt(
                        institutionId,
                        UUID.randomUUID(),
                        encrypted
                )
        );
    }

    @Test
    void shouldRejectAnotherInstitution() {

        byte[] encrypted = protection.encrypt(
                institutionId,
                studentId,
                photo
        );

        assertThrows(
                DataProtectionException.class,
                () -> protection.decrypt(
                        UUID.randomUUID(),
                        studentId,
                        encrypted
                )
        );
    }

    @Test
    void shouldRejectModifiedPhoto() {

        byte[] encrypted = protection.encrypt(
                institutionId,
                studentId,
                photo
        );

        encrypted[encrypted.length - 1] ^= 1;

        assertThrows(
                DataProtectionException.class,
                () -> protection.decrypt(
                        institutionId,
                        studentId,
                        encrypted
                )
        );
    }
}