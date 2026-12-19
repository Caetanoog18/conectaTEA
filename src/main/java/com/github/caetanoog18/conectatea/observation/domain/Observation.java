package com.github.caetanoog18.conectatea.observation.domain;
import com.github.caetanoog18.conectatea.identity.domain.UserRole;
import java.util.Set;
import java.util.HashSet;

import com.github.caetanoog18.conectatea.privacy.crypto.DataLookupService;
import com.github.caetanoog18.conectatea.privacy.protection.FieldProtectionService;
import com.github.caetanoog18.conectatea.privacy.protection.ProtectedEntity;
import com.github.caetanoog18.conectatea.privacy.protection.ProtectedEntityListener;
import com.github.caetanoog18.conectatea.privacy.protection.ProtectedField;


import com.github.caetanoog18.conectatea.consent.domain.ConsentPurpose;
import com.github.caetanoog18.conectatea.identity.domain.User;
import com.github.caetanoog18.conectatea.student.domain.Student;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@jakarta.persistence.EntityListeners(ProtectedEntityListener.class)
@Table(name = "observations")
public class Observation implements ProtectedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false, updatable = false)
    private Student student;

    @Column(
            name = "institution_id",
            nullable = false,
            updatable = false
    )
    private UUID protectionScope;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_user_id", nullable = false, updatable = false)
    private User author;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40, updatable = false)
    private ConsentPurpose purpose;

    @jakarta.persistence.Transient
    private String title;

    @jakarta.persistence.Transient
    private String content;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;


    @Column(
            name = "medical_note",
            nullable = false,
            updatable = false
    )
    private boolean medicalNote;

    @jakarta.persistence.ElementCollection(
            fetch = FetchType.LAZY
    )
    @jakarta.persistence.CollectionTable(
            name = "observation_audience",
            joinColumns = @JoinColumn(
                    name = "observation_id"
            )
    )
    @Enumerated(EnumType.STRING)
    @Column(
            name = "viewer_role",
            nullable = false,
            length = 40
    )
    private Set<UserRole> audience = new HashSet<>();

    protected Observation() {
    }

    public Observation(
            Student student,
            User author,
            ConsentPurpose purpose,
            String title,
            String content,
            Instant occurredAt
    ) {

        this(
                student,
                author,
                purpose,
                title,
                content,
                occurredAt,
                null
        );
    }

    public Observation(
            Student student,
            User author,
            ConsentPurpose purpose,
            String title,
            String content,
            Instant occurredAt,
            Set<UserRole> visibleTo
    ) {

        this.student = Objects.requireNonNull(
                student,
                "Student is required"
        );

        Objects.requireNonNull(
                author,
                "Author is required"
        );

        this.medicalNote =
                author.getRole() == UserRole.PHYSICIAN;

        if (visibleTo != null) {

            if (!medicalNote) {
                throw new IllegalArgumentException(
                        "Only physicians can select an audience"
                );
            }

            Set<UserRole> allowedRoles = Set.of(
                    UserRole.TEACHER,
                    UserRole.AEE_TEACHER,
                    UserRole.PSYCHOLOGIST,
                    UserRole.PEDAGOGICAL_COORDINATOR,
                    UserRole.PHYSICIAN
            );

            if (visibleTo.stream().anyMatch(
                    role -> role == null || !allowedRoles.contains(role)
            )) {
                throw new IllegalArgumentException(
                        "Invalid observation audience"
                );
            }

            this.audience.addAll(visibleTo);
        }

        this.protectionScope = student.getInstitutionId();
        this.author = Objects.requireNonNull(author, "Author is required");

        if (purpose != ConsentPurpose.EDUCATIONAL_SUPPORT && purpose != ConsentPurpose.MULTIPROFESSIONAL_MONITORING) {
            throw new IllegalArgumentException("Invalid observation purpose");
        }

        this.purpose = purpose;
        this.title = requiredText(title, 120, "Title");
        this.content = requiredText(content, 5000, "Content");

        this.occurredAt = Objects.requireNonNull(occurredAt, "Occurrence date is required");

        if (occurredAt.isAfter(Instant.now())) {
            throw new IllegalArgumentException("Occurrence date cannot be in the future");
        }
    }

    private static String requiredText(String value, int maxLength, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }

        String normalized = value.strip();

        if (normalized.length() > maxLength) {
            throw new IllegalArgumentException(field + " exceeds maximum length");
        }

        return normalized;
    }

    public UUID getId() {
        return id;
    }

    public Student getStudent() {
        return student;
    }

    public User getAuthor() {
        return author;
    }

    public ConsentPurpose getPurpose() {
        return purpose;
    }

    public String getTitle() {
        return title;
    }

    public String getContent() {
        return content;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Column(name = "title_encrypted", columnDefinition = "bytea")
    private byte[] titleEncrypted;

    @Column(name = "content_encrypted", columnDefinition = "bytea")
    private byte[] contentEncrypted;

    @Override
    public void protectFields(
            FieldProtectionService protection,
            DataLookupService lookup
    ) {

        java.util.UUID scope =
                java.util.Objects.requireNonNull(protectionScope);

        java.util.Objects.requireNonNull(id);

        this.titleEncrypted = protection.protectText(
                scope,
                id,
                ProtectedField.OBSERVATION_TITLE,
                title
        );

        this.contentEncrypted = protection.protectText(
                scope,
                id,
                ProtectedField.OBSERVATION_CONTENT,
                content
        );

    }

    @Override
    public void recoverFields(
            FieldProtectionService protection,
            DataLookupService lookup
    ) {

        java.util.UUID scope =
                java.util.Objects.requireNonNull(protectionScope);

        java.util.Objects.requireNonNull(id);

        this.title = protection.recoverText(scope, id, ProtectedField.OBSERVATION_TITLE, titleEncrypted);

        this.content = protection.recoverText(scope, id, ProtectedField.OBSERVATION_CONTENT, contentEncrypted);

    }

    public boolean isMedicalNote() {
        return medicalNote;
    }

    public Set<UserRole> getAudience() {
        return Set.copyOf(audience);
    }

}
