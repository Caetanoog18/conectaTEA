package com.github.caetanoog18.conectatea.privacy.export;

import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.Period;
import java.util.Collection;
import java.util.Objects;

@Service
public class AnonymousStatisticsCsvService {
    private static final int MINIMUM_GROUP_SIZE = 10;

    public byte[] export(Collection<LocalDate> birthDates, LocalDate referenceDate) {
        Objects.requireNonNull(birthDates);
        Objects.requireNonNull(referenceDate);

        long[] counts = new long[5];

        for (LocalDate birthDate : birthDates) {

            if (birthDate == null || birthDate.isAfter(referenceDate)) {
                continue;
            }

            int age = Period.between(
                    birthDate,
                    referenceDate
            ).getYears();

            int group = group(age);

            counts[group]++;
        }

        String[] labels = {
                "0 a 5 anos",
                "6 a 10 anos",
                "11 a 14 anos",
                "15 a 17 anos",
                "18 anos ou mais"
        };

        StringBuilder csv = new StringBuilder();

        csv.append("Faixa etária;Quantidade\r\n");

        for (int i = 0; i < counts.length; i++) {

            if (counts[i] < MINIMUM_GROUP_SIZE) {
                continue;
            }

            csv.append(labels[i])
                    .append(';')
                    .append(counts[i])
                    .append("\r\n");
        }

        return csv.toString()
                .getBytes(StandardCharsets.UTF_8);
    }

    private int group(int age) {

        if (age <= 5) {
            return 0;
        }

        if (age <= 10) {
            return 1;
        }

        if (age <= 14) {
            return 2;
        }

        if (age <= 17) {
            return 3;
        }

        return 4;
    }
}