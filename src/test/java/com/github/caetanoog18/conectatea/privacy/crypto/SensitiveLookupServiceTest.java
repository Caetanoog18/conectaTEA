package com.github.caetanoog18.conectatea.privacy.crypto;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.spec.SecretKeySpec;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SensitiveLookupServiceTest {
    private DataLookupService lookup;

    @BeforeEach
    void setup() {

        byte[] key = new byte[32];

        new SecureRandom().nextBytes(key);

        lookup = new DataLookupService(
                new SecretKeySpec(
                        key,
                        "HmacSHA256"
                )
        );
    }

    @Test
    void shouldNormalizeEmail() {

        assertArrayEquals(
                lookup.emailIndex("TESTE@EXEMPLO.COM"),
                lookup.emailIndex("teste@exemplo.com")
        );
    }

    @Test
    void shouldTrimEmail() {

        assertArrayEquals(
                lookup.emailIndex(" teste@exemplo.com "),
                lookup.emailIndex("teste@exemplo.com")
        );
    }

    @Test
    void shouldGenerateDifferentEmailIndexes() {

        assertFalse(
                Arrays.equals(
                        lookup.emailIndex("a@exemplo.com"),
                        lookup.emailIndex("b@exemplo.com")
                )
        );
    }

    @Test
    void shouldNormalizeEnrollmentNumber() {

        UUID school = UUID.randomUUID();

        assertArrayEquals(
                lookup.enrollmentIndex(school, "abc-123"),
                lookup.enrollmentIndex(school, "ABC-123")
        );
    }

    @Test
    void shouldIsolateEnrollmentByInstitution() {

        assertFalse(
                Arrays.equals(
                        lookup.enrollmentIndex(
                                UUID.randomUUID(),
                                "ABC-123"
                        ),
                        lookup.enrollmentIndex(
                                UUID.randomUUID(),
                                "ABC-123"
                        )
                )
        );
    }

    @Test
    void shouldRejectBlankEmail() {

        assertThrows(
                IllegalArgumentException.class,
                () -> lookup.emailIndex(" ")
        );
    }

    @Test
    void shouldRejectBlankEnrollment() {

        assertThrows(
                IllegalArgumentException.class,
                () -> lookup.enrollmentIndex(
                        UUID.randomUUID(),
                        " "
                )
        );
    }

    @Test
    void shouldGenerateThirtyTwoBytes() {
        assertEquals(
                32,
                lookup.emailIndex("teste@exemplo.com").length
        );
    }
}