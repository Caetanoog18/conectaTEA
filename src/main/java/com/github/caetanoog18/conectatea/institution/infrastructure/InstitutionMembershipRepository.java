package com.github.caetanoog18.conectatea.institution.infrastructure;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.EntityGraph;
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

    @EntityGraph(attributePaths = "user")
    Page<InstitutionMembership> findAllById_InstitutionId(UUID institutionId, Pageable pageable);

    @EntityGraph(attributePaths = "user")
    Optional<InstitutionMembership> findById_InstitutionIdAndId_UserId(UUID institutionId, UUID userId);

    long countById_UserId(UUID userId);

    @Modifying
    @Query(value = """
            INSERT INTO institution_memberships (institution_id, user_id, role, active)
            SELECT :institutionId, id, role, active FROM users WHERE id = :userId
            ON CONFLICT (institution_id, user_id) DO NOTHING
            """, nativeQuery = true)
    void registerAccount(@Param("institutionId") UUID institutionId, @Param("userId") UUID userId);

    @EntityGraph(attributePaths = "institution")
    @Query("""
            SELECT membership
            FROM InstitutionMembership membership
            JOIN membership.user account
            WHERE account.emailLookup = :#{@dataLookupService.emailIndex(#email)}
              AND account.active = true
              AND membership.active = true
            ORDER BY membership.id.institutionId
            """)
    List<InstitutionMembership> findActiveByUserEmail(@Param("email") String email);

    @EntityGraph(attributePaths = "institution")
    @Query("""
            SELECT membership
            FROM InstitutionMembership membership
            JOIN membership.user account
            WHERE account.emailLookup = :#{@dataLookupService.emailIndex(#email)}
              AND membership.id.institutionId = :institutionId
              AND account.active = true
              AND membership.active = true
            """)
    Optional<InstitutionMembership> findActiveByUserEmailAndInstitutionId(
            @Param("email") String email,
            @Param("institutionId") UUID institutionId
    );
}