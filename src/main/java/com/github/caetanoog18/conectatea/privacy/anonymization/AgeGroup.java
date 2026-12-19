package com.github.caetanoog18.conectatea.privacy.anonymization;

public enum AgeGroup {
    ZERO_TO_FOUR("0 a 4 anos"),
    FIVE_TO_SEVEN("5 a 7 anos"),
    EIGHT_TO_TEN("8 a 10 anos"),
    ELEVEN_TO_THIRTEEN("11 a 13 anos"),
    FOURTEEN_TO_SEVENTEEN("14 a 17 anos"),
    EIGHTEEN_OR_MORE("18 anos ou mais");

    private final String label;

    AgeGroup(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static AgeGroup fromAge(int age) {
        if (age < 0 || age > 130) {
            throw new IllegalArgumentException(
                    "Invalid age"
            );
        }

        if (age <= 4) {
            return ZERO_TO_FOUR;
        }

        if (age <= 7) {
            return FIVE_TO_SEVEN;
        }

        if (age <= 10) {
            return EIGHT_TO_TEN;
        }

        if (age <= 13) {
            return ELEVEN_TO_THIRTEEN;
        }

        if (age <= 17) {
            return FOURTEEN_TO_SEVENTEEN;
        }

        return EIGHTEEN_OR_MORE;
    }
}