package com.github.caetanoog18.conectatea.identity.invitation;

import com.github.caetanoog18.conectatea.identity.domain.UserRole;

import java.time.Instant;
import java.util.UUID;

public record Invitation(
        UUID id,
        UUID institutionId,
        UUID invitedBy,
        String email,
        UserRole role,
        Instant expiresAt,
        Instant acceptedAt,
        Instant revokedAt
) {
    public boolean isAvailableAt(Instant now) {
        return acceptedAt == null
                && revokedAt == null
                && expiresAt.isAfter(now);
    }
}