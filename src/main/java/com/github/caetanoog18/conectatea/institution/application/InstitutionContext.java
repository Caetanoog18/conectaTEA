package com.github.caetanoog18.conectatea.institution.application;

import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import com.github.caetanoog18.conectatea.institution.domain.InstitutionMembership;

import java.util.Objects;
import java.util.UUID;

public record InstitutionContext(UUID institutionId, UUID userId, UserRole role) {
    public InstitutionContext {
        Objects.requireNonNull(institutionId);
        Objects.requireNonNull(userId);
        Objects.requireNonNull(role);
    }

    public static InstitutionContext from(InstitutionMembership membership) {
        return new InstitutionContext(
                membership.getId().getInstitutionId(),
                membership.getId().getUserId(),
                membership.getRole()
        );
    }
}