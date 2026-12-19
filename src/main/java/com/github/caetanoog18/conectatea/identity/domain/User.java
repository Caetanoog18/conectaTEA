package com.github.caetanoog18.conectatea.identity.domain;

import com.github.caetanoog18.conectatea.privacy.crypto.DataLookupService;
import com.github.caetanoog18.conectatea.privacy.protection.FieldProtectionService;
import com.github.caetanoog18.conectatea.privacy.protection.ProtectedEntity;
import com.github.caetanoog18.conectatea.privacy.protection.ProtectedEntityListener;
import com.github.caetanoog18.conectatea.privacy.protection.ProtectedField;


import com.github.caetanoog18.conectatea.shared.domain.Cpf;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table(name = "users")
public class User implements ProtectedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @jakarta.persistence.Transient
    private String fullName;

    @jakarta.persistence.Transient
    private String email;

    @Column(name = "token_version", nullable = false)
    private long tokenVersion;

    @Column(name = "password_hash", nullable = false, length = 60)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private UserRole role;

    @Column(nullable = false)
    private boolean active;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @jakarta.persistence.Transient
    private String cpf;

    protected User() {
    }

    public User(String fullName, String email, String passwordHash, UserRole role, String cpf) {
        this.fullName = fullName;
        this.email = normalizeEmail(email);
        this.passwordHash = passwordHash;
        this.role = role;
        this.cpf = Cpf.normalize(cpf);

        // Sinaliza ao Hibernate uma alteração
        // nos atributos protegidos.
        this.cpfEncrypted = new byte[0];
        this.active = true;
        this.tokenVersion = 0L;
    }

    public UUID getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public UserRole getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    public long getTokenVersion() {return tokenVersion;}

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public String getCpf() {
        return cpf;
    }

    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
        incrementTokenVersion();
    }

    public void deactivate() {
        if (active) {
            active = false;
            incrementTokenVersion();
        }
    }

    public void activate() {
        if (!active) {
            active = true;
            incrementTokenVersion();
        }
    }

    private void incrementTokenVersion() {
        tokenVersion++;
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    @Column(name = "cpf_encrypted", columnDefinition = "bytea")
    private byte[] cpfEncrypted;

    @Column(name = "full_name_encrypted", columnDefinition = "bytea")
    private byte[] fullNameEncrypted;

    @Column(name = "email_encrypted", columnDefinition = "bytea")
    private byte[] emailEncrypted;

    @Column(name = "cpf_lookup", columnDefinition = "bytea")
    private byte[] cpfLookup;

    @Column(name = "email_lookup", columnDefinition = "bytea")
    private byte[] emailLookup;

    @Override
    public void protectFields(
            FieldProtectionService protection,
            DataLookupService lookup
    ) {

        java.util.UUID scope =
                java.util.Objects.requireNonNull(FieldProtectionService.GLOBAL_SCOPE);

        java.util.Objects.requireNonNull(id);

        this.cpfEncrypted = protection.protectText(
                scope,
                id,
                ProtectedField.USER_CPF,
                cpf
        );

        this.fullNameEncrypted = protection.protectText(
                scope,
                id,
                ProtectedField.USER_FULL_NAME,
                fullName
        );

        this.emailEncrypted = protection.protectText(
                scope,
                id,
                ProtectedField.USER_EMAIL,
                email
        );

        this.cpfLookup =
                lookup.cpfIndex(scope, cpf);

        this.emailLookup =
                lookup.emailIndex(email);

    }

    @Override
    public void recoverFields(
            FieldProtectionService protection,
            DataLookupService lookup
    ) {

        java.util.UUID scope =
                java.util.Objects.requireNonNull(FieldProtectionService.GLOBAL_SCOPE);

        java.util.Objects.requireNonNull(id);

        this.cpf = protection.recoverText(scope, id, ProtectedField.USER_CPF, cpfEncrypted);

        this.fullName = protection.recoverText(scope, id, ProtectedField.USER_FULL_NAME, fullNameEncrypted);

        this.email = protection.recoverText(scope, id, ProtectedField.USER_EMAIL, emailEncrypted);

        if (cpfLookup == null || !java.security.MessageDigest.isEqual(
                cpfLookup,
                lookup.cpfIndex(scope, cpf)
        )) {
            throw new IllegalStateException("Invalid protected index");
        }

        if (emailLookup == null || !java.security.MessageDigest.isEqual(
                emailLookup,
                lookup.emailIndex(email)
        )) {
            throw new IllegalStateException("Invalid protected index");
        }

    }
}
