package com.github.caetanoog18.conectatea.privacy.export;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AnonymousStatisticsCsvServiceTest {
    private final AnonymousStatisticsCsvService service = new AnonymousStatisticsCsvService();
    private final LocalDate reference = LocalDate.of(2026, 12, 19);

    @Test
    void shouldSuppressSmallGroups() {

        String csv = export(
                Collections.nCopies(
                        9,
                        LocalDate.of(2020, 1, 1)
                )
        );

        assertEquals(
                "Faixa etária;Quantidade\r\n",
                csv
        );
    }

    @Test
    void shouldIncludeGroupsWithTenStudents() {

        String csv = export(
                Collections.nCopies(
                        10,
                        LocalDate.of(2020, 1, 1)
                )
        );

        assertTrue(csv.contains("6 a 10 anos;10"));
    }

    @Test
    void shouldNotExposeBirthDates() {

        String csv = export(
                Collections.nCopies(
                        15,
                        LocalDate.of(2020, 1, 1)
                )
        );

        assertFalse(csv.contains("2020-01-01"));
        assertFalse(csv.contains("01/01/2020"));
    }

    @Test
    void shouldIgnoreFutureBirthDates() {

        String csv = export(
                Collections.nCopies(
                        20,
                        LocalDate.of(2030, 1, 1)
                )
        );

        assertEquals(
                "Faixa etária;Quantidade\r\n",
                csv
        );
    }

    @Test
    void shouldHandleEmptyCollection() {

        assertEquals(
                "Faixa etária;Quantidade\r\n",
                export(List.of())
        );
    }

    private String export(List<LocalDate> dates) {

        return new String(
                service.export(dates, reference),
                StandardCharsets.UTF_8
        );
    }
}