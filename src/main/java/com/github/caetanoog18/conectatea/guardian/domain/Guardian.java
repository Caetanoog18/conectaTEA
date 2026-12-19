package com.github.caetanoog18.conectatea.guardian.domain;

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
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Entity
@jakarta.persistence.EntityListeners(ProtectedEntityListener.class)
@Table(name = "guardians")
public class Guardian implements ProtectedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "institution_id", updatable = false)
    private UUID institutionId;

    @Column(name = "user_id")
    private UUID userId;

    @jakarta.persistence.Transient
    private String fullName;

    @jakarta.persistence.Transient
    private String cpf;

    @jakarta.persistence.Transient
    private String email;

    @jakarta.persistence.Transient
    private String phone;

    @Column(nullable = false)
    private boolean active;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Guardian() {
    }

    public void update(
            String fullName,
            String cpf,
            String email,
            String phone,
            UUID userId
    ) {
        this.fullName = fullName.trim();
        this.cpf = Cpf.normalize(cpf);

        // Sinaliza ao Hibernate uma alteração
        // nos atributos protegidos.
        this.cpfEncrypted = new byte[0];
        this.email = normalizeEmail(email);
        this.phone = normalizeDigits(phone);
        this.userId = userId;
    }

    public Guardian(
            String fullName,
            String cpf,
            String email,
            String phone,
            UUID userId
    ) {
        update(fullName, cpf, email, phone, userId);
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

    public UUID getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getCpf() {
        return cpf;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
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

    private static String normalizeDigits(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        return value.replaceAll("\\D", "");
    }

    private static String normalizeEmail(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim().toLowerCase(Locale.ROOT);
    }

    @Column(name = "cpf_encrypted", columnDefinition = "bytea")
    private byte[] cpfEncrypted;

    @Column(name = "full_name_encrypted", columnDefinition = "bytea")
    private byte[] fullNameEncrypted;

    @Column(name = "email_encrypted", columnDefinition = "bytea")
    private byte[] emailEncrypted;

    @Column(name = "phone_encrypted", columnDefinition = "bytea")
    private byte[] phoneEncrypted;

    @Column(name = "cpf_lookup", columnDefinition = "bytea")
    private byte[] cpfLookup;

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
                ProtectedField.GUARDIAN_CPF,
                cpf
        );

        this.fullNameEncrypted = protection.protectText(
                scope,
                id,
                ProtectedField.GUARDIAN_FULL_NAME,
                fullName
        );

        this.emailEncrypted = protection.protectText(
                scope,
                id,
                ProtectedField.GUARDIAN_EMAIL,
                email
        );

        this.phoneEncrypted = protection.protectText(
                scope,
                id,
                ProtectedField.GUARDIAN_PHONE,
                phone
        );

        this.cpfLookup =
                lookup.cpfIndex(scope, cpf);

    }

    @Override
    public void recoverFields(
            FieldProtectionService protection,
            DataLookupService lookup
    ) {

        java.util.UUID scope =
                java.util.Objects.requireNonNull(institutionId);

        java.util.Objects.requireNonNull(id);

        this.cpf = protection.recoverText(scope, id, ProtectedField.GUARDIAN_CPF, cpfEncrypted);

        this.fullName = protection.recoverText(scope, id, ProtectedField.GUARDIAN_FULL_NAME, fullNameEncrypted);

        this.email = protection.recoverText(scope, id, ProtectedField.GUARDIAN_EMAIL, emailEncrypted);

        this.phone = protection.recoverText(scope, id, ProtectedField.GUARDIAN_PHONE, phoneEncrypted);

        if (cpfLookup == null || !java.security.MessageDigest.isEqual(
                cpfLookup,
                lookup.cpfIndex(scope, cpf)
        )) {
            throw new IllegalStateException("Invalid protected index");
        }

    }
}
