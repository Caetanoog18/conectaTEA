CREATE TABLE user_invitations (
                                  id UUID PRIMARY KEY,
                                  institution_id UUID NOT NULL REFERENCES institutions(id),
                                  invited_by UUID NOT NULL REFERENCES users(id),
                                  email VARCHAR(254) NOT NULL,
                                  role VARCHAR(40) NOT NULL,
                                  token_hash VARCHAR(64) NOT NULL UNIQUE,
                                  created_at TIMESTAMPTZ NOT NULL,
                                  expires_at TIMESTAMPTZ NOT NULL,
                                  accepted_at TIMESTAMPTZ,
                                  revoked_at TIMESTAMPTZ,

                                  CONSTRAINT ck_user_invitations_role
                                      CHECK (
                                          role IN (
                                                   'ADMINISTRATOR',
                                                   'PEDAGOGICAL_COORDINATOR',
                                                   'TEACHER',
                                                   'AEE_TEACHER',
                                                   'PSYCHOLOGIST',
                                                   'PHYSICIAN',
                                                   'LEGAL_GUARDIAN'
                                              )
                                          ),

                                  CONSTRAINT ck_user_invitations_expiration
                                      CHECK (expires_at > created_at),

                                  CONSTRAINT ck_user_invitations_status
                                      CHECK (
                                          accepted_at IS NULL
                                              OR revoked_at IS NULL
                                          ),

                                  CONSTRAINT ck_user_invitations_email
                                      CHECK (email = lower(trim(email)))
);

CREATE UNIQUE INDEX uk_user_invitations_pending
    ON user_invitations (institution_id, email)
    WHERE accepted_at IS NULL
      AND revoked_at IS NULL;

CREATE INDEX idx_user_invitations_institution_created
    ON user_invitations (institution_id, created_at DESC);

CREATE INDEX idx_user_invitations_expiration
    ON user_invitations (expires_at)
    WHERE accepted_at IS NULL
      AND revoked_at IS NULL;