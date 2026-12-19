package com.github.caetanoog18.conectatea.student.infrastructure;

import com.github.caetanoog18.conectatea.consent.domain.ConsentPurpose;
import com.github.caetanoog18.conectatea.consent.domain.ConsentStatus;
import com.github.caetanoog18.conectatea.student.domain.Student;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import java.util.List;

public interface StudentRepository extends JpaRepository<Student, UUID> {
    Page<Student> findAllByInstitutionId(UUID institutionId, Pageable pageable);
    Optional<Student> findByIdAndInstitutionId(UUID id, UUID institutionId);
    List<Student> findStudentsByInstitutionId(UUID institutionId, Pageable pageable);

    @org.springframework.data.jpa.repository.Query("select count(x) > 0 from Student x where x.institutionId = ?1 and x.cpfLookup = ?#{@dataLookupService.cpfIndex([0],[1])}")
    boolean existsByInstitutionIdAndCpf(UUID school, String value);

    @org.springframework.data.jpa.repository.Query("select count(x) > 0 from Student x where x.institutionId = ?1 and x.cpfLookup = ?#{@dataLookupService.cpfIndex([0],[1])} and x.id <> ?3")
    boolean existsByInstitutionIdAndCpfAndIdNot(UUID school, String value, UUID id);

    @org.springframework.data.jpa.repository.Query("select x from Student x where x.institutionId = ?1 and x.cpfLookup = ?#{@dataLookupService.cpfIndex([0],[1])}")
    Optional<Student> findByInstitutionIdAndCpf(UUID school, String value);

    @org.springframework.data.jpa.repository.Query("select count(x) > 0 from Student x where x.institutionId = ?1 and x.enrollmentNumberLookup = ?#{@dataLookupService.enrollmentIndex([0],[1])}")
    boolean existsByInstitutionIdAndEnrollmentNumberIgnoreCase(UUID school, String value);

    @org.springframework.data.jpa.repository.Query("select count(x) > 0 from Student x where x.institutionId = ?1 and x.enrollmentNumberLookup = ?#{@dataLookupService.enrollmentIndex([0],[1])} and x.id <> ?3")
    boolean existsByInstitutionIdAndEnrollmentNumberIgnoreCaseAndIdNot(UUID school, String value, UUID id);

    @org.springframework.data.jpa.repository.Query("select x from Student x where x.institutionId = ?1 and x.enrollmentNumberLookup = ?#{@dataLookupService.enrollmentIndex([0],[1])}")
    Optional<Student> findByInstitutionIdAndEnrollmentNumberIgnoreCase(UUID school, String value);

    @Query("""
            select s
            from Student s
            where s.institutionId = :institutionId
              and s.active = true
              and exists (
                  select l.id
                  from StudentProfessionalLink l
                  where l.student = s
                    and l.professional.id = :professionalId
                    and l.active = true
                    and l.startedOn <= :referenceDate
              )
              and exists (
                  select c.id
                  from ConsentTerm c
                  join c.studentGuardian sg
                  join sg.guardian g
                  where sg.student = s
                    and sg.legalGuardian = true
                    and g.active = true
                    and c.status = :status
                    and c.grantedAt <= :referenceInstant
                    and (
                        c.validUntil is null
                        or c.validUntil >= :referenceDate
                    )
                    and :requiredPurpose member of c.purposes
                    and :sharingPurpose member of c.purposes
              )
            """)
    Page<Student> findAccessibleToProfessional(
            @Param("institutionId") UUID institutionId,
            @Param("professionalId") UUID professionalId,
            @Param("status") ConsentStatus status,
            @Param("referenceInstant") Instant referenceInstant,
            @Param("referenceDate") LocalDate referenceDate,
            @Param("requiredPurpose") ConsentPurpose requiredPurpose,
            @Param("sharingPurpose") ConsentPurpose sharingPurpose,
            Pageable pageable
    );
}