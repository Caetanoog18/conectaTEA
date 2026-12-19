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

class MedicalDocumentProtectionTest {
    private MedicalDocumentProtection protection;
    private UUID institutionId;
    private UUID documentId;

    @BeforeEach
    void setup() {
        SecureRandom random = new SecureRandom();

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

        protection = new MedicalDocumentProtection(
                new FieldProtectionService(
                        encryption,
                        lookup
                )
        );

        institutionId = UUID.randomUUID();

        documentId = UUID.randomUUID();
    }

    @Test
    void shouldRecoverDocumentTitle() {

        String title = "Relatório médico";

        byte[] encrypted = protection.encryptTitle(
                institutionId,
                documentId,
                title
        );

        assertEquals(
                title,
                protection.decryptTitle(
                        institutionId,
                        documentId,
                        encrypted
                )
        );
    }

    @Test
    void shouldRecoverDocumentContent() {

        byte[] content = randomBytes(4096);

        byte[] encrypted = protection.encryptContent(
                institutionId,
                documentId,
                content
        );

        assertArrayEquals(
                content,
                protection.decryptContent(
                        institutionId,
                        documentId,
                        encrypted,
                        content.length
                )
        );
    }

    @Test
    void shouldSupportTenMegabytes() {

        byte[] content = randomBytes(
                10 * 1024 * 1024
        );

        byte[] encrypted = protection.encryptContent(
                institutionId,
                documentId,
                content
        );

        assertArrayEquals(
                content,
                protection.decryptContent(
                        institutionId,
                        documentId,
                        encrypted,
                        content.length
                )
        );
    }

    @Test
    void shouldRejectInvalidDocumentSize() {

        byte[] content = randomBytes(100);

        byte[] encrypted = protection.encryptContent(
                institutionId,
                documentId,
                content
        );

        assertThrows(
                IllegalStateException.class,
                () -> protection.decryptContent(
                        institutionId,
                        documentId,
                        encrypted,
                        101
                )
        );
    }

    @Test
    void shouldRejectAnotherInstitution() {

        byte[] content = randomBytes(100);

        byte[] encrypted = protection.encryptContent(
                institutionId,
                documentId,
                content
        );

        assertThrows(
                DataProtectionException.class,
                () -> protection.decryptContent(
                        UUID.randomUUID(),
                        documentId,
                        encrypted,
                        content.length
                )
        );
    }

    @Test
    void shouldRejectModifiedDocument() {

        byte[] content = randomBytes(100);

        byte[] encrypted = protection.encryptContent(
                institutionId,
                documentId,
                content
        );

        encrypted[encrypted.length - 1] ^= 1;

        assertThrows(
                DataProtectionException.class,
                () -> protection.decryptContent(
                        institutionId,
                        documentId,
                        encrypted,
                        content.length
                )
        );
    }

    private byte[] randomBytes(int size) {
        byte[] bytes = new byte[size];

        new SecureRandom().nextBytes(bytes);

        return bytes;
    }
}