package com.github.caetanoog18.conectatea.privacy.anonymization;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AggregateStatisticsServiceTest {
    private final AggregateStatisticsService service = new AggregateStatisticsService();
    private static final LocalDate REFERENCE = LocalDate.of(2026, 12, 19);

    @Test
    void shouldSuppressSmallGroups() {
        var dates = Collections.nCopies(9, LocalDate.of(2020, 1, 1));

        assertThat(service.aggregate(dates, REFERENCE))
                .isEmpty();
    }

    @Test
    void shouldPublishEligibleGroups() {
        var dates = Collections.nCopies(
                10,
                LocalDate.of(2020, 1, 1)
        );

        var result = service.aggregate(
                dates,
                REFERENCE
        );

        assertThat(result).hasSize(1);

        assertThat(result.getFirst().ageGroup())
                .isEqualTo("5 a 7 anos");

        assertThat(result.getFirst().count())
                .isEqualTo(10);
    }

    @Test
    void shouldRejectFutureBirthDates() {
        assertThatThrownBy(
                () -> service.aggregate(
                        List.of(REFERENCE.plusDays(1)),
                        REFERENCE
                )
        ).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldSupportEmptyInput() {
        assertThat(
                service.aggregate(List.of(), REFERENCE)
        ).isEmpty();
    }

    @Test
    void shouldClassifyAgeBoundaries() {
        assertThat(AgeGroup.fromAge(4))
                .isEqualTo(AgeGroup.ZERO_TO_FOUR);

        assertThat(AgeGroup.fromAge(5))
                .isEqualTo(AgeGroup.FIVE_TO_SEVEN);

        assertThat(AgeGroup.fromAge(8))
                .isEqualTo(AgeGroup.EIGHT_TO_TEN);

        assertThat(AgeGroup.fromAge(11))
                .isEqualTo(AgeGroup.ELEVEN_TO_THIRTEEN);

        assertThat(AgeGroup.fromAge(14))
                .isEqualTo(AgeGroup.FOURTEEN_TO_SEVENTEEN);

        assertThat(AgeGroup.fromAge(18))
                .isEqualTo(AgeGroup.EIGHTEEN_OR_MORE);
    }

    @Test
    void shouldRejectNegativeAge() {
        assertThatThrownBy(() -> AgeGroup.fromAge(-1)).isInstanceOf(IllegalArgumentException.class);
    }
}