CREATE TABLE invitation_outbox (
                                   id UUID PRIMARY KEY,
                                   invitation_id UUID NOT NULL,
                                   institution_id UUID NOT NULL,
                                   token_encrypted BYTEA,
                                   status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
                                   attempts INTEGER NOT NULL DEFAULT 0,
                                   publish_attempts INTEGER NOT NULL DEFAULT 0,
                                   next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                   publish_after TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                   created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                   updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                   published_at TIMESTAMPTZ,
                                   completed_at TIMESTAMPTZ,
                                   last_error VARCHAR(80),

                                   CONSTRAINT fk_invitation_outbox_invitation
                                       FOREIGN KEY (invitation_id)
                                           REFERENCES user_invitations(id)
                                           ON DELETE CASCADE,

                                   CONSTRAINT fk_invitation_outbox_institution
                                       FOREIGN KEY (institution_id)
                                           REFERENCES institutions(id),

                                   CONSTRAINT uk_invitation_outbox_invitation
                                       UNIQUE (invitation_id),

                                   CONSTRAINT ck_invitation_outbox_status
                                       CHECK (
                                           status IN (
                                                      'PENDING',
                                                      'SENT',
                                                      'CANCELLED',
                                                      'DEAD_PENDING',
                                                      'DEAD'
                                               )
                                           ),

                                   CONSTRAINT ck_invitation_outbox_attempts
                                       CHECK (attempts >= 0 AND publish_attempts >= 0),

                                   CONSTRAINT ck_invitation_outbox_token
                                       CHECK (
                                           (status = 'PENDING' AND token_encrypted IS NOT NULL)
                                               OR
                                           (status <> 'PENDING' AND token_encrypted IS NULL)
                                           )
);

CREATE INDEX idx_invitation_outbox_pending
    ON invitation_outbox (publish_after, next_attempt_at, created_at)
    WHERE status IN ('PENDING', 'DEAD_PENDING');

CREATE INDEX idx_invitation_outbox_institution
    ON invitation_outbox (institution_id, created_at);

CREATE INDEX idx_invitation_outbox_completed
    ON invitation_outbox (completed_at)
    WHERE completed_at IS NOT NULL;