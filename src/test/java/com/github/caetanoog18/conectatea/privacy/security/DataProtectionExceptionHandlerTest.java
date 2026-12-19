package com.github.caetanoog18.conectatea.privacy.security;

import com.github.caetanoog18.conectatea.privacy.api.DataProtectionExceptionHandler;
import com.github.caetanoog18.conectatea.privacy.crypto.DataProtectionException;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import static org.junit.jupiter.api.Assertions.*;

class DataProtectionExceptionHandlerTest {
    private final DataProtectionExceptionHandler handler = new DataProtectionExceptionHandler();

    @Test
    void shouldReturnInternalServerError() {
        var response = handler.handle(
                new DataProtectionException(
                        "Internal cryptographic failure"
                )
        );

        assertEquals(
                HttpStatus.INTERNAL_SERVER_ERROR,
                response.getStatusCode()
        );
    }

    @Test
    void shouldHideOriginalExceptionMessage() {

        String sensitive = "SENSITIVE_TEST_VALUE";

        var response = handler.handle(
                new DataProtectionException(sensitive)
        );

        assertNotNull(response.getBody());

        assertFalse(
                response.getBody()
                        .toString()
                        .contains(sensitive)
        );
    }

    @Test
    void shouldGenerateIncidentIdentifier() {

        var response = handler.handle(
                new DataProtectionException(
                        "Internal failure"
                )
        );

        assertNotNull(response.getBody());

        assertNotNull(response.getBody().getProperties());

        assertTrue(
                response.getBody()
                        .getProperties()
                        .containsKey("incidentId")
        );
    }

    @Test
    void shouldPreventCaching() {

        var response = handler.handle(
                new DataProtectionException(
                        "Internal failure"
                )
        );

        assertEquals(
                "no-store",
                response.getHeaders().getCacheControl()
        );
    }
}