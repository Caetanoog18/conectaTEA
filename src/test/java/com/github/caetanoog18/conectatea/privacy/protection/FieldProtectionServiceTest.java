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

class FieldProtectionServiceTest {
    private FieldProtectionService service;
    private UUID school;
    private UUID record;

    @BeforeEach
    void setup() {
        byte[] encryptionKey = new byte[32];
        byte[] lookupKey = new byte[32];

        SecureRandom random = new SecureRandom();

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

        service = new FieldProtectionService(
                encryption,
                lookup
        );

        school = UUID.randomUUID();

        record = UUID.randomUUID();
    }

    @Test
    void shouldRecoverObservation() {

        String original = "Observação pedagógica com acentuação.";

        byte[] encrypted = service.protectText(
                school,
                record,
                ProtectedField.OBSERVATION_CONTENT,
                original
        );

        assertEquals(
                original,
                service.recoverText(
                        school,
                        record,
                        ProtectedField.OBSERVATION_CONTENT,
                        encrypted
                )
        );
    }

    @Test
    void shouldGenerateDifferentCiphertexts() {

        byte[] first = encrypt("Mesmo conteúdo");

        byte[] second = encrypt("Mesmo conteúdo");

        assertFalse(Arrays.equals(first, second));
    }

    @Test
    void shouldRejectAnotherInstitution() {

        byte[] encrypted = encrypt("Teste");

        assertThrows(
                DataProtectionException.class,
                () -> service.recoverText(
                        UUID.randomUUID(),
                        record,
                        ProtectedField.OBSERVATION_CONTENT,
                        encrypted
                )
        );
    }

    @Test
    void shouldRejectAnotherRecord() {

        byte[] encrypted = encrypt("Teste");

        assertThrows(
                DataProtectionException.class,
                () -> service.recoverText(
                        school,
                        UUID.randomUUID(),
                        ProtectedField.OBSERVATION_CONTENT,
                        encrypted
                )
        );
    }

    @Test
    void shouldRejectAnotherField() {

        byte[] encrypted = encrypt("Teste");

        assertThrows(
                DataProtectionException.class,
                () -> service.recoverText(
                        school,
                        record,
                        ProtectedField.OBSERVATION_TITLE,
                        encrypted
                )
        );
    }

    @Test
    void shouldRejectModifiedContent() {

        byte[] encrypted = encrypt("Teste");

        encrypted[encrypted.length - 1] ^= 1;

        assertThrows(
                DataProtectionException.class,
                () -> service.recoverText(
                        school,
                        record,
                        ProtectedField.OBSERVATION_CONTENT,
                        encrypted
                )
        );
    }

    @Test
    void shouldRecoverBinaryDocument() {

        byte[] original = new byte[4096];

        new SecureRandom().nextBytes(original);

        byte[] encrypted = service.protectBytes(
                school,
                record,
                ProtectedField.MEDICAL_DOCUMENT_CONTENT,
                original
        );

        assertArrayEquals(
                original,
                service.recoverBytes(
                        school,
                        record,
                        ProtectedField.MEDICAL_DOCUMENT_CONTENT,
                        encrypted
                )
        );
    }

    @Test
    void shouldRecoverPortrait() {

        byte[] original = {1, 2, 3, 4, 5};

        byte[] encrypted = service.protectBytes(
                school,
                record,
                ProtectedField.STUDENT_PORTRAIT,
                original
        );

        assertArrayEquals(
                original,
                service.recoverBytes(
                        school,
                        record,
                        ProtectedField.STUDENT_PORTRAIT,
                        encrypted
                )
        );
    }

    @Test
    void shouldGenerateStableCpfIndex() {

        String cpf = "12345678909";

        assertArrayEquals(
                service.cpfIndex(school, cpf),
                service.cpfIndex(school, cpf)
        );
    }

    @Test
    void shouldIsolateCpfIndexesByInstitution() {

        String cpf = "12345678909";

        assertFalse(
                Arrays.equals(
                        service.cpfIndex(school, cpf),
                        service.cpfIndex(
                                UUID.randomUUID(),
                                cpf
                        )
                )
        );
    }

    @Test
    void shouldPreserveOptionalNullValues() {

        assertNull(
                service.protectText(
                        school,
                        record,
                        ProtectedField.STUDENT_PREFERRED_NAME,
                        null
                )
        );
    }

    @Test
    void shouldReturnActiveKeyVersion() {
        assertEquals(1, service.activeKeyVersion());
    }

    private byte[] encrypt(String value) {

        return service.protectText(
                school,
                record,
                ProtectedField.OBSERVATION_CONTENT,
                value
        );
    }
}