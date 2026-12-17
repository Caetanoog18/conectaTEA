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

    boolean existsByInstitutionIdAndCpf(UUID institutionId, String cpf);
    boolean existsByInstitutionIdAndCpfAndIdNot(UUID institutionId, String cpf, UUID id);
    boolean existsByInstitutionIdAndUserId(UUID institutionId, UUID userId);
    boolean existsByInstitutionIdAndUserIdAndIdNot(UUID institutionId, UUID userId, UUID id);

    Optional<Guardian> findByCpf(String cpf);
    boolean existsByCpf(String cpf);
    boolean existsByCpfAndIdNot(String cpf, UUID id);
    boolean existsByUserId(UUID userId);
    boolean existsByUserIdAndIdNot(UUID userId, UUID id);
}