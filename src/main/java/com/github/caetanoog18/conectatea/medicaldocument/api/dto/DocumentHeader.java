package com.github.caetanoog18.conectatea.medicaldocument.api.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record DocumentHeader(
        UUID id,
        UUID studentId,
        byte[] title,
        LocalDate issuedOn,
        UUID author,
        byte[] name,
        long size,
        Instant created
) {
}