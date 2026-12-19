# ConectaTEA — Secure Logging Policy

## 1. Prohibited log content

Application logs must not contain:

- Plaintext passwords.
- Password hashes.
- Authentication tokens.
- Refresh tokens.
- Session cookies.
- Cryptographic keys.
- CPF values.
- Medical document contents.
- Student photographs.
- Observation contents.
- Complete request bodies containing personal data.
- Database connection credentials.

## 2. Recommended event fields

Security and operational events should use:

- Timestamp.
- Request identifier.
- Event type.
- Outcome.
- Internal actor identifier when justified.
- Institution identifier when justified.
- Resource identifier when justified.
- Technical error category.

## 3. Error handling

External error responses must avoid:

- Internal stack traces.
- SQL statements.
- Credentials.
- Cryptographic material.
- Internal filesystem paths.
- Personal information unrelated to the request.

## 4. Access

Operational logs and audit records must have restricted
access.

Access permissions must be reviewed periodically.

## 5. Retention

Log retention must follow the approved retention policy.

## 6. Verification

Automated regression tests should verify that sensitive
values are absent from logs and external error responses.

This policy must be verified against the application
before production deployment.