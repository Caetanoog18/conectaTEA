package com.github.caetanoog18.conectatea.student.domain;

import com.github.caetanoog18.conectatea.privacy.crypto.DataLookupService;
import com.github.caetanoog18.conectatea.privacy.protection.FieldProtectionService;
import com.github.caetanoog18.conectatea.privacy.protection.ProtectedEntity;
import com.github.caetanoog18.conectatea.privacy.protection.ProtectedEntityListener;
import com.github.caetanoog18.conectatea.privacy.protection.ProtectedField;


import com.github.caetanoog18.conectatea.shared.domain.Cpf;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

@Entity
@jakarta.persistence.EntityListeners(ProtectedEntityListener.class)
@Table(name = "students")
public class Student implements ProtectedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Version
    @Column(name = "row_version", nullable = false)
    private long version;

    @Column(name = "institution_id", updatable = false)
    private UUID institutionId;

    @jakarta.persistence.Transient
    private String fullName;

    @jakarta.persistence.Transient
    private String preferredName;

    @jakarta.persistence.Transient
    private LocalDate birthDate;

    @jakarta.persistence.Transient
    private String enrollmentNumber;

    @Column(name = "school_year", nullable = false)
    private int schoolYear;

    @Column(name = "grade_level", nullable = false, length = 50)
    private String gradeLevel;

    @Column(name = "class_name", length = 30)
    private String className;

    @jakarta.persistence.Transient
    private String cpf;

    @Column(nullable = false)
    private boolean active;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Student() {
    }

    public void update(
            String fullName,
            String preferredName,
            LocalDate birthDate,
            String enrollmentNumber,
            int schoolYear,
            String gradeLevel,
            String className,
            String cpf
    ) {
        this.fullName = fullName.trim();
        this.preferredName = normalizeOptionalText(preferredName);
        this.birthDate = birthDate;
        this.enrollmentNumber = enrollmentNumber
                .trim()
                .toUpperCase(Locale.ROOT);
        this.schoolYear = schoolYear;
        this.gradeLevel = gradeLevel.trim();
        this.className = normalizeOptionalText(className);
        this.cpf = Cpf.normalize(cpf);

        this.cpfEncrypted = new byte[0];
    }

    public Student(
            String fullName,
            String preferredName,
            LocalDate birthDate,
            String enrollmentNumber,
            int schoolYear,
            String gradeLevel,
            String className,
            String cpf
    ) {
        update(
                fullName,
                preferredName,
                birthDate,
                enrollmentNumber,
                schoolYear,
                gradeLevel,
                className,
                cpf
        );

        this.active = true;
    }

    public UUID getInstitutionId() {
        return institutionId;
    }

    public void assignInstitution(UUID institutionId) {
        if (this.institutionId != null || id != null) {
            throw new IllegalStateException("Institution assignment is only allowed before creation");
        }

        this.institutionId = java.util.Objects.requireNonNull(institutionId);
    }

    public UUID getId() {
        return id;
    }

    public long getVersion() {return version;}

    public String getFullName() {
        return fullName;
    }

    public String getPreferredName() {
        return preferredName;
    }

    public LocalDate getBirthDate() {
        return birthDate;
    }

    public String getEnrollmentNumber() {
        return enrollmentNumber;
    }

    public int getSchoolYear() {
        return schoolYear;
    }

    public String getGradeLevel() {
        return gradeLevel;
    }

    public String getClassName() {
        return className;
    }

    public String getCpf() {
        return cpf;
    }

    public boolean isActive() {
        return active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void activate() {
        this.active = true;
    }

    public void deactivate() {
        this.active = false;
    }

    private static String normalizeOptionalText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }

    @Column(name = "cpf_encrypted", columnDefinition = "bytea")
    private byte[] cpfEncrypted;

    @Column(name = "full_name_encrypted", columnDefinition = "bytea")
    private byte[] fullNameEncrypted;

    @Column(name = "preferred_name_encrypted", columnDefinition = "bytea")
    private byte[] preferredNameEncrypted;

    @Column(name = "birth_date_encrypted", columnDefinition = "bytea")
    private byte[] birthDateEncrypted;

    @Column(name = "enrollment_number_encrypted", columnDefinition = "bytea")
    private byte[] enrollmentNumberEncrypted;

    @Column(name = "cpf_lookup", columnDefinition = "bytea")
    private byte[] cpfLookup;

    @Column(name = "enrollment_number_lookup", columnDefinition = "bytea")
    private byte[] enrollmentNumberLookup;

    @Override
    public void protectFields(
            FieldProtectionService protection,
            DataLookupService lookup
    ) {

        java.util.UUID scope =
                java.util.Objects.requireNonNull(institutionId);

        java.util.Objects.requireNonNull(id);

        this.cpfEncrypted = protection.protectText(
                scope,
                id,
                ProtectedField.STUDENT_CPF,
                cpf
        );

        this.fullNameEncrypted = protection.protectText(
                scope,
                id,
                ProtectedField.STUDENT_FULL_NAME,
                fullName
        );

        this.preferredNameEncrypted = protection.protectText(
                scope,
                id,
                ProtectedField.STUDENT_PREFERRED_NAME,
                preferredName
        );

        this.birthDateEncrypted = protection.protectText(
                scope,
                id,
                ProtectedField.STUDENT_BIRTH_DATE,
                birthDate.toString()
        );

        this.enrollmentNumberEncrypted = protection.protectText(
                scope,
                id,
                ProtectedField.STUDENT_ENROLLMENT,
                enrollmentNumber
        );

        this.cpfLookup =
                lookup.cpfIndex(scope, cpf);

        this.enrollmentNumberLookup =
                lookup.enrollmentIndex(scope, enrollmentNumber);

    }

    @Override
    public void recoverFields(
            FieldProtectionService protection,
            DataLookupService lookup
    ) {

        java.util.UUID scope =
                java.util.Objects.requireNonNull(institutionId);

        java.util.Objects.requireNonNull(id);

        this.cpf = protection.recoverText(scope, id, ProtectedField.STUDENT_CPF, cpfEncrypted);

        this.fullName = protection.recoverText(scope, id, ProtectedField.STUDENT_FULL_NAME, fullNameEncrypted);

        this.preferredName = protection.recoverText(scope, id, ProtectedField.STUDENT_PREFERRED_NAME, preferredNameEncrypted);

        this.birthDate = LocalDate.parse(protection.recoverText(scope, id, ProtectedField.STUDENT_BIRTH_DATE, birthDateEncrypted));

        this.enrollmentNumber = protection.recoverText(scope, id, ProtectedField.STUDENT_ENROLLMENT, enrollmentNumberEncrypted);

        if (cpfLookup == null || !java.security.MessageDigest.isEqual(
                cpfLookup,
                lookup.cpfIndex(scope, cpf)
        )) {
            throw new IllegalStateException("Invalid protected index");
        }

        if (enrollmentNumberLookup == null || !java.security.MessageDigest.isEqual(
                enrollmentNumberLookup,
                lookup.enrollmentIndex(scope, enrollmentNumber)
        )) {
            throw new IllegalStateException("Invalid protected index");
        }

    }
}
