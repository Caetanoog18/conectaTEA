# ConectaTEA — Security and Privacy Architecture

## 1. Objective

Establish the technical foundations for protecting
personal information and sensitive educational and
health records.

## 2. Architectural principles

- Least privilege.
- Institution isolation.
- Data minimization.
- Explicit authorization.
- Defense in depth.
- Separation of cryptographic keys.
- Secure defaults.
- Automated regression testing.
- Privacy by design.

## 3. Cryptographic foundation

The initial cryptographic components use:

- AES-256-GCM.
- 96-bit random nonces.
- 128-bit authentication tags.
- Versioned encryption keys.
- Context-bound authenticated encryption.
- HMAC-SHA-256 for exact lookup indexes.

The encryption context includes institution, record,
field and key version.

Cryptographic primitives are provided by the Java
Cryptography Architecture.

## 4. Key management

Encryption keys must remain outside the repository.

Encryption keys and lookup keys must be independent.

Key rotation must preserve access to previously
encrypted records until migration is completed.

Production deployments require an approved secret
management solution and tested recovery procedures.

## 5. Data anonymization

The initial aggregation component provides:

- Age generalization.
- Aggregated counts.
- Suppression of groups containing fewer than
  ten records.
- Output without direct personal identifiers.

These controls alone do not establish irreversible
anonymization.

Academic datasets require a documented assessment
of reidentification risk.

## 6. Concurrency

Cryptographic operations use independent Cipher
and Mac instances.

The development test suite includes concurrent
encryption and decryption operations.

Further performance measurements belong to the
concurrency and parallelism stage.

## 7. Automated quality controls

The proposed continuous integration workflow includes:

- Java compilation and verification.
- Backend automated tests.
- Angular automated tests.
- Angular production build.
- npm dependency audit.
- Dependency update proposals.

## 8. Current implementation boundaries

The initial cryptographic services are independent
components.

Their existence does not establish that application
records are encrypted at rest.

The following activities remain subject to integration
and independent verification:

- Entity-level data protection.
- Existing record migration.
- Production key management.
- Backup encryption and restoration.
- Retention automation.
- Security review of application data flows.
- Authorization and privacy regression verification.
- Production infrastructure validation.

## 9. Academic evaluation

Performance experiments must use synthetic information.

Measurements must document:

- Hardware configuration.
- Java runtime.
- Database configuration.
- Worker count.
- Dataset size.
- Execution duration.
- Throughput.
- Response-time percentiles.
- CPU utilization.
- Memory utilization.
- Functional correctness.