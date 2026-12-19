package com.github.caetanoog18.conectatea.privacy.protection;

import com.github.caetanoog18.conectatea.privacy.crypto.DataEncryptionService;
import com.github.caetanoog18.conectatea.privacy.crypto.DataLookupService;
import com.github.caetanoog18.conectatea.privacy.crypto.DataProtectionException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.spec.SecretKeySpec;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ObservationProtectionTest {
    private ObservationProtection protection;
    private UUID institutionId;
    private UUID observationId;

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

        protection = new ObservationProtection(
                new FieldProtectionService(
                        encryption,
                        lookup
                )
        );

        institutionId = UUID.randomUUID();

        observationId = UUID.randomUUID();
    }

    @Test
    void shouldRecoverTitle() {

        String title = "Acompanhamento pedagógico";

        byte[] encrypted = protection.encryptTitle(
                institutionId,
                observationId,
                title
        );

        assertEquals(
                title,
                protection.decryptTitle(
                        institutionId,
                        observationId,
                        encrypted
                )
        );
    }

    @Test
    void shouldRecoverContent() {

        String content = "Atividade realizada em sala.";

        byte[] encrypted = protection.encryptContent(
                institutionId,
                observationId,
                content
        );

        assertEquals(
                content,
                protection.decryptContent(
                        institutionId,
                        observationId,
                        encrypted
                )
        );
    }

    @Test
    void shouldRejectAnotherObservation() {

        byte[] encrypted = protection.encryptContent(
                institutionId,
                observationId,
                "Conteúdo"
        );

        assertThrows(
                DataProtectionException.class,
                () -> protection.decryptContent(
                        institutionId,
                        UUID.randomUUID(),
                        encrypted
                )
        );
    }

    @Test
    void shouldRejectAnotherInstitution() {

        byte[] encrypted = protection.encryptTitle(
                institutionId,
                observationId,
                "Título"
        );

        assertThrows(
                DataProtectionException.class,
                () -> protection.decryptTitle(
                        UUID.randomUUID(),
                        observationId,
                        encrypted
                )
        );
    }

    @Test
    void shouldRejectExchangedFields() {

        byte[] encrypted = protection.encryptTitle(
                institutionId,
                observationId,
                "Título"
        );

        assertThrows(
                DataProtectionException.class,
                () -> protection.decryptContent(
                        institutionId,
                        observationId,
                        encrypted
                )
        );
    }

    @Test
    void shouldGenerateDifferentCiphertexts() {

        byte[] first = protection.encryptContent(
                institutionId,
                observationId,
                "Conteúdo"
        );

        byte[] second = protection.encryptContent(
                institutionId,
                observationId,
                "Conteúdo"
        );

        assertFalse(Arrays.equals(first, second));
    }

    @Test
    void shouldSupportMaximumContentLength() {

        String content = "á".repeat(5000);

        byte[] encrypted = protection.encryptContent(
                institutionId,
                observationId,
                content
        );

        assertEquals(
                content,
                protection.decryptContent(
                        institutionId,
                        observationId,
                        encrypted
                )
        );
    }
}