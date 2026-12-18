package com.github.caetanoog18.conectatea.institution.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class InstitutionMembershipId implements Serializable {
    @Column(name = "institution_id", nullable = false)
    private UUID institutionId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    protected InstitutionMembershipId() {
    }

    public InstitutionMembershipId(UUID institutionId, UUID userId) {
        this.institutionId = Objects.requireNonNull(institutionId);
        this.userId = Objects.requireNonNull(userId);
    }

    public UUID getInstitutionId() {
        return institutionId;
    }

    public UUID getUserId() {
        return userId;
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }

        if (!(object instanceof InstitutionMembershipId other)) {
            return false;
        }

        return Objects.equals(institutionId, other.institutionId)
                && Objects.equals(userId, other.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(institutionId, userId);
    }
}