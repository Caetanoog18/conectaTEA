package com.github.caetanoog18.conectatea.student.api;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

public final class StudentAge {
    private static final ZoneId BRAZIL_TIME_ZONE = ZoneId.of("America/Sao_Paulo");
    private static final String UNKNOWN_AGE = "Não informada";

    private StudentAge() {
    }

    public static String at(LocalDate birthDate, Instant referenceInstant) {
        Objects.requireNonNull(referenceInstant, "Reference instant is required");

        LocalDate referenceDate = referenceInstant
                .atZone(BRAZIL_TIME_ZONE)
                .toLocalDate();

        if (birthDate == null || birthDate.isAfter(referenceDate)) {
            return UNKNOWN_AGE;
        }

        long totalMonths = calculateCompleteMonths(birthDate, referenceDate);

        long years = totalMonths / 12;
        long months = totalMonths % 12;

        LocalDate lastCompletedMonth = birthDate.plusMonths(totalMonths);

        long days = ChronoUnit.DAYS.between(lastCompletedMonth, referenceDate);

        return formatAge(years, months, days);
    }

    private static long calculateCompleteMonths(LocalDate birthDate, LocalDate referenceDate) {
        long totalMonths = ChronoUnit.MONTHS.between(birthDate.withDayOfMonth(1), referenceDate.withDayOfMonth(1));

        LocalDate anniversary = birthDate.plusMonths(totalMonths);

        if (anniversary.isAfter(referenceDate)) {
            totalMonths--;
        }

        return totalMonths;
    }

    private static String formatAge(long years, long months, long days) {
        return "%s, %s e %s".formatted(
                formatUnit(years, "ano", "anos"),
                formatUnit(months, "mês", "meses"),
                formatUnit(days, "dia", "dias")
        );
    }

    private static String formatUnit(long value, String singular, String plural) {
        return value + " " + (value == 1 ? singular : plural);
    }
}