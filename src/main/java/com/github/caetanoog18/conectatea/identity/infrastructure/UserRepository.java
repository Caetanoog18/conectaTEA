package com.github.caetanoog18.conectatea.identity.infrastructure;

import com.github.caetanoog18.conectatea.identity.domain.User;
import com.github.caetanoog18.conectatea.identity.domain.UserRole;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Collection;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    @Query("""
            select u from User u
            where u.active = true and u.role in :roles
              and exists (
                  select m.id.userId from InstitutionMembership m
                  where m.user = u and m.id.institutionId = :institutionId
                    and m.active = true and m.role = u.role
              )
            """)
    Page<User> findSchoolProfessionals(
            @Param("institutionId") UUID institutionId,
            @Param("roles") Collection<UserRole> roles,
            Pageable pageable
    );

    @Query("""
            select u from User u
            where u.id = :userId and exists (
                select m.id.userId from InstitutionMembership m
                where m.user = u and m.id.institutionId = :institutionId
                  and m.active = true and m.role = u.role
            )
            """)
    Optional<User> findSchoolMember(
            @Param("userId") UUID userId,
            @Param("institutionId") UUID institutionId
    );

    @org.springframework.data.jpa.repository.Query("select u from User u where u.emailLookup = ?#{@dataLookupService.emailIndex([0])}")
    Optional<User> findByEmailIgnoreCase(String email);
    @org.springframework.data.jpa.repository.Query("select count(u) > 0 from User u where u.emailLookup = ?#{@dataLookupService.emailIndex([0])}")
    boolean existsByEmailIgnoreCase(String email);
    @org.springframework.data.jpa.repository.Query("select count(u) > 0 from User u where u.cpfLookup = ?#{@dataLookupService.cpfIndex(T(com.github.caetanoog18.conectatea.privacy.protection.FieldProtectionService).GLOBAL_SCOPE,[0])}")
    boolean existsByCpf(String cpf);
    Page<User> findByActiveTrueAndRoleIn(Collection<UserRole> roles, Pageable pageable);
}