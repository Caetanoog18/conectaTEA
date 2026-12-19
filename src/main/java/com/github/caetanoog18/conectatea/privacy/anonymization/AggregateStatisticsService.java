package com.github.caetanoog18.conectatea.privacy.anonymization;

import java.time.LocalDate;
import java.time.Period;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Objects;

public final class AggregateStatisticsService {
    private static final int MINIMUM_GROUP_SIZE = 10;

    public List<AgeStatistics> aggregate(Collection<LocalDate> birthDates, LocalDate referenceDate) {
        Objects.requireNonNull(birthDates);
        Objects.requireNonNull(referenceDate);

        var counts = new EnumMap<AgeGroup, Long>(AgeGroup.class);

        for (LocalDate birthDate : birthDates) {
            Objects.requireNonNull(birthDate);

            if (birthDate.isAfter(referenceDate)) {
                throw new IllegalArgumentException(
                        "Invalid birth date"
                );
            }

            int age = Period.between(
                    birthDate,
                    referenceDate
            ).getYears();

            AgeGroup group = AgeGroup.fromAge(age);

            counts.merge(
                    group,
                    1L,
                    Long::sum
            );
        }

        return counts.entrySet()
                .stream()
                .filter(entry ->
                        entry.getValue() >= MINIMUM_GROUP_SIZE
                )
                .map(entry ->
                        new AgeStatistics(
                                entry.getKey().label(),
                                entry.getValue()
                        )
                )
                .toList();
    }

    public record AgeStatistics(String ageGroup, long count) {
    }
}