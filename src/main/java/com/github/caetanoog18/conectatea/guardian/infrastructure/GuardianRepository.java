package com.github.caetanoog18.conectatea.guardian.infrastructure;

import com.github.caetanoog18.conectatea.guardian.domain.Guardian;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface GuardianRepository extends JpaRepository<Guardian, UUID> {
    Page<Guardian> findAllByInstitutionId(UUID institutionId, Pageable pageable);

    Optional<Guardian> findByIdAndInstitutionId(UUID id, UUID institutionId);

    @org.springframework.data.jpa.repository.Query("select count(x) > 0 from Guardian x where x.institutionId = ?1 and x.cpfLookup = ?#{@dataLookupService.cpfIndex([0],[1])}")
    boolean existsByInstitutionIdAndCpf(UUID school, String value);

    @org.springframework.data.jpa.repository.Query("select count(x) > 0 from Guardian x where x.institutionId = ?1 and x.cpfLookup = ?#{@dataLookupService.cpfIndex([0],[1])} and x.id <> ?3")
    boolean existsByInstitutionIdAndCpfAndIdNot(UUID school, String value, UUID id);

    @org.springframework.data.jpa.repository.Query("select x from Guardian x where x.institutionId = ?1 and x.cpfLookup = ?#{@dataLookupService.cpfIndex([0],[1])}")
    Optional<Guardian> findByInstitutionIdAndCpf(UUID school, String value);

    boolean existsByInstitutionIdAndUserId(UUID institutionId, UUID userId);
    boolean existsByInstitutionIdAndUserIdAndIdNot(UUID institutionId, UUID userId, UUID id);

    boolean existsByUserId(UUID userId);
    boolean existsByUserIdAndIdNot(UUID userId, UUID id);
}