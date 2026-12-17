package com.github.caetanoog18.conectatea.institution.infrastructure;

import com.github.caetanoog18.conectatea.institution.domain.InstitutionMembership;
import com.github.caetanoog18.conectatea.institution.domain.InstitutionMembershipId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InstitutionMembershipRepository
        extends JpaRepository<InstitutionMembership, InstitutionMembershipId> {

    @Query("""
            SELECT membership
            FROM InstitutionMembership membership
            JOIN membership.user account
            WHERE LOWER(account.email) = LOWER(:email)
              AND account.active = true
              AND membership.active = true
            ORDER BY membership.id.institutionId
            """)
    List<InstitutionMembership> findActiveByUserEmail(@Param("email") String email);

    @Query("""
            SELECT membership
            FROM InstitutionMembership membership
            JOIN membership.user account
            WHERE LOWER(account.email) = LOWER(:email)
              AND membership.id.institutionId = :institutionId
              AND account.active = true
              AND membership.active = true
            """)
    Optional<InstitutionMembership> findActiveByUserEmailAndInstitutionId(
            @Param("email") String email,
            @Param("institutionId") UUID institutionId
    );
}