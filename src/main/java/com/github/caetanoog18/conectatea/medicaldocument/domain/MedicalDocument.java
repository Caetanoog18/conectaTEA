package com.github.caetanoog18.conectatea.medicaldocument.domain;

import com.github.caetanoog18.conectatea.privacy.crypto.DataLookupService;
import com.github.caetanoog18.conectatea.privacy.protection.FieldProtectionService;
import com.github.caetanoog18.conectatea.privacy.protection.ProtectedEntity;
import com.github.caetanoog18.conectatea.privacy.protection.ProtectedEntityListener;
import com.github.caetanoog18.conectatea.privacy.protection.ProtectedField;


import com.github.caetanoog18.conectatea.identity.domain.User;
import com.github.caetanoog18.conectatea.student.domain.Student;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@jakarta.persistence.EntityListeners(ProtectedEntityListener.class)
@Table(name = "medical_documents")
public class MedicalDocument implements ProtectedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "student_id",
            nullable = false,
            updatable = false
    )
    private Student student;

    @Column(
            name = "institution_id",
            nullable = false,
            updatable = false
    )
    private UUID protectionScope;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "uploaded_by_user_id",
            nullable = false,
            updatable = false
    )
    private User uploadedBy;

    @jakarta.persistence.Transient
    private String title;

    @Column(name = "issued_on", nullable = false, updatable = false)
    private LocalDate issuedOn;

    @Column(name = "size_bytes", nullable = false, updatable = false)
    private long sizeBytes;

    @jakarta.persistence.Transient
    private byte[] content;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected MedicalDocument() {
    }

    public MedicalDocument(
            Student student,
            User uploadedBy,
            String title,
            LocalDate issuedOn,
            byte[] content
    ) {
        this.student = student;
        this.protectionScope = student.getInstitutionId();
        this.uploadedBy = uploadedBy;
        this.title = title;
        this.issuedOn = issuedOn;
        this.content = content.clone();
        this.sizeBytes = content.length;
    }

    public UUID getId() {
        return id;
    }

    public Student getStudent() {
        return student;
    }

    public User getUploadedBy() {
        return uploadedBy;
    }

    public String getTitle() {
        return title;
    }

    public LocalDate getIssuedOn() {
        return issuedOn;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public byte[] getContent() {
        return content.clone();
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
                ProtectedField.MEDICAL_DOCUMENT_TITLE,
                title
        );

        this.contentEncrypted = protection.protectBytes(
                scope,
                id,
                ProtectedField.MEDICAL_DOCUMENT_CONTENT,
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

        this.title = protection.recoverText(scope, id, ProtectedField.MEDICAL_DOCUMENT_TITLE, titleEncrypted);

        this.content = protection.recoverBytes(scope, id, ProtectedField.MEDICAL_DOCUMENT_CONTENT, contentEncrypted);


        if (content == null || content.length != sizeBytes) {
            throw new IllegalStateException(
                    "Invalid recovered document size"
            );
        }
    }
}
