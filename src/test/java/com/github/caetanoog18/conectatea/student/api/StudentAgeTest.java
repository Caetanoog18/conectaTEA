package com.github.caetanoog18.conectatea.student.api;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StudentAgeTest {
    @Test
    void shouldCalculateYearsMonthsAndDays() {
        LocalDate birthDate = LocalDate.of(2021, 6, 1);

        Instant reference = Instant.parse(
                "2026-12-18T15:00:00Z"
        );

        String age = StudentAge.at(birthDate, reference);

        assertEquals(
                "5 anos, 6 meses e 17 dias",
                age
        );
    }

    @Test
    void shouldUseBrazilianTimeZone() {
        LocalDate birthDate = LocalDate.of(2021, 6, 1);

        Instant reference = Instant.parse(
                "2026-12-19T02:59:59Z"
        );

        String age = StudentAge.at(birthDate, reference);

        assertEquals(
                "5 anos, 6 meses e 17 dias",
                age
        );
    }

    @Test
    void shouldUpdateAgeAtLocalMidnight() {
        LocalDate birthDate = LocalDate.of(2021, 6, 1);

        Instant reference = Instant.parse(
                "2026-12-19T03:00:00Z"
        );

        String age = StudentAge.at(birthDate, reference);

        assertEquals(
                "5 anos, 6 meses e 18 dias",
                age
        );
    }

    @Test
    void shouldHandleLeapYearBirthdays() {
        LocalDate birthDate = LocalDate.of(2024, 2, 29);

        Instant reference = Instant.parse(
                "2025-02-28T12:00:00Z"
        );

        String age = StudentAge.at(birthDate, reference);

        assertEquals(
                "1 ano, 0 meses e 0 dias",
                age
        );
    }

    @Test
    void shouldHandleLastDayOfShorterMonth() {
        LocalDate birthDate = LocalDate.of(2026, 1, 31);

        Instant reference = Instant.parse(
                "2026-02-28T12:00:00Z"
        );

        String age = StudentAge.at(birthDate, reference);

        assertEquals(
                "0 anos, 1 mês e 0 dias",
                age
        );
    }

    @Test
    void shouldHandleNewbornStudent() {
        LocalDate birthDate = LocalDate.of(2026, 12, 18);

        Instant reference = Instant.parse(
                "2026-12-18T12:00:00Z"
        );

        String age = StudentAge.at(birthDate, reference);

        assertEquals(
                "0 anos, 0 meses e 0 dias",
                age
        );
    }

    @Test
    void shouldUseSingularUnits() {
        LocalDate birthDate = LocalDate.of(2025, 11, 17);

        Instant reference = Instant.parse(
                "2026-12-18T12:00:00Z"
        );

        String age = StudentAge.at(birthDate, reference);

        assertEquals(
                "1 ano, 1 mês e 1 dia",
                age
        );
    }

    @Test
    void shouldHandleMissingBirthDate() {
        Instant reference = Instant.parse(
                "2026-12-18T12:00:00Z"
        );

        String age = StudentAge.at(null, reference);

        assertEquals("Não informada", age);
    }

    @Test
    void shouldHandleFutureBirthDate() {
        LocalDate birthDate = LocalDate.of(2027, 1, 1);

        Instant reference = Instant.parse(
                "2026-12-18T12:00:00Z"
        );

        String age = StudentAge.at(birthDate, reference);

        assertEquals("Não informada", age);
    }

    @Test
    void shouldRejectMissingReferenceInstant() {
        LocalDate birthDate = LocalDate.of(2021, 6, 1);

        assertThrows(
                NullPointerException.class,
                () -> StudentAge.at(birthDate, null)
        );
    }
}