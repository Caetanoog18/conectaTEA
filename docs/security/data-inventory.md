# ConectaTEA — Data Inventory and Classification

## 1. Purpose

This document describes the personal data processed by
ConectaTEA and establishes the initial requirements for
data protection, encryption, anonymization and retention.

## 2. Scope

The initial inventory covers:

- PostgreSQL database.
- Redis cache.
- Authentication and browser sessions.
- Student photographs.
- Medical documents.
- Professional observations.
- Generated PDF reports.
- Application logs.
- Audit events.
- Database backups.
- Academic and statistical exports.

## 3. Classification levels

| Level | Classification | Description |
|---|---|---|
| 1 | Public | Information approved for public disclosure |
| 2 | Internal | Operational information |
| 3 | Confidential | Personal and identifying information |
| 4 | Restricted | Health, authentication and highly confidential information |

## 4. Database inventory

| Table | Relevant information | Classification |
|---|---|---|
| users | Name, CPF, email | Confidential |
| users | Password hash, token version | Restricted |
| institutions | Institutional identification and contacts | Confidential |
| institution_memberships | Memberships and roles | Confidential |
| students | Name, CPF, birth date and enrollment | Confidential |
| guardians | Name, CPF, email and telephone | Confidential |
| student_guardians | Family and legal relationships | Restricted |
| consent_terms | Consent records and revocation reasons | Restricted |
| consent_term_purposes | Authorized processing purposes | Restricted |
| student_professional_links | Professional relationships | Restricted |
| observations | Professional observations | Restricted |
| medical_documents | Medical documents and metadata | Restricted |
| student_portraits | Student photographs | Restricted |
| audit_events | Access and activity records | Restricted |
| browser_sessions | Session identifiers and access hashes | Restricted |
| browser_refresh_tokens | Refresh token hashes | Restricted |
| user_invitations | Invitation identifiers and token hashes | Restricted |

## 5. Planned protection controls

### 5.1 Encryption

- Authenticated encryption for selected sensitive fields.
- Independent encryption and lookup keys.
- External secret management.
- Key versioning and rotation.
- Separation between encrypted data and key material.
- Encryption of database backups.
- Transport encryption in production.

### 5.2 Authentication

- Adaptive password hashing.
- Session expiration.
- Session revocation.
- Refresh token lifecycle management.
- Restricted access to authentication metadata.

### 5.3 Authorization

- Institution-based isolation.
- Role-based authorization.
- Professional assignment verification.
- Consent validation.
- Purpose-based access restrictions.
- Authorization regression tests.

### 5.4 Data minimization

- Avoid unnecessary collection of personal information.
- Avoid sensitive information in application logs.
- Restrict sensitive cache entries.
- Limit information included in generated reports.
- Use synthetic data in development and testing.

### 5.5 Anonymization

- Remove direct identifiers.
- Generalize indirect identifiers.
- Suppress small statistical groups when necessary.
- Exclude photographs and original medical documents.
- Review free-text information.
- Evaluate reidentification risk before release.

Pseudonymized information remains subject to personal
data protection requirements.

## 6. Migration considerations

Existing database constraints must be reviewed before
introducing application-level encryption.

Special attention is required for:

- CPF validation functions.
- CPF uniqueness constraints.
- Institution-scoped indexes.
- Medical document size validation.
- Observation content length.
- Existing student photographs.
- Referential integrity.

Existing Flyway migrations must remain unchanged.

Schema changes must be introduced through new migrations.

## 7. Retention and disposal

Retention periods must be defined according to the
processing purpose, applicable obligations and institutional
requirements.

Deletion procedures must consider:

- Primary database records.
- Cached information.
- Generated reports.
- Stored documents.
- Backups.
- Audit records.
- Legal preservation requirements.

## 8. Verification

Planned verification activities include:

- Encryption and decryption tests.
- Data integrity tests.
- Key rotation tests.
- Backup restoration tests.
- Authorization regression tests.
- Institution isolation tests.
- Consent revocation tests.
- Anonymization validation.
- Performance benchmarks.

## 9. Implementation status

Initial inventory completed at database schema level.

The controls described in this document are planned
requirements unless their implementation has been
independently verified.

Application-level data flows, retention periods and
operational configurations remain subject to review.

## 10. References

- Brazilian General Data Protection Law, Law 13.709/2018.
- ANPD Statement CD/ANPD No. 1/2023.
- OWASP Application Security Verification Standard.
- OWASP Cryptographic Storage Cheat Sheet.
- OWASP Secrets Management Cheat Sheet.