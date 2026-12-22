CREATE TABLE notification_inbox (
                                    event_id UUID PRIMARY KEY,
                                    event_version INTEGER NOT NULL,
                                    event_type VARCHAR(80) NOT NULL,
                                    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
                                    attempts INTEGER NOT NULL DEFAULT 0,
                                    next_attempt_at TIMESTAMPTZ DEFAULT CURRENT_TIMESTAMP,
                                    processing_owner UUID,
                                    processing_until TIMESTAMPTZ,
                                    last_error VARCHAR(80),
                                    received_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                    completed_at TIMESTAMPTZ,

                                    CONSTRAINT ck_notification_inbox_version
                                        CHECK (event_version > 0),

                                    CONSTRAINT ck_notification_inbox_event_type
                                        CHECK (length(trim(event_type)) > 0),

                                    CONSTRAINT ck_notification_inbox_status
                                        CHECK (
                                            status IN (
                                                       'PENDING',
                                                       'PROCESSING',
                                                       'SENT',
                                                       'DEAD',
                                                       'CANCELLED'
                                                )
                                            ),

                                    CONSTRAINT ck_notification_inbox_attempts
                                        CHECK (attempts >= 0),

                                    CONSTRAINT ck_notification_inbox_processing
                                        CHECK (
                                            (
                                                status = 'PROCESSING'
                                                    AND processing_owner IS NOT NULL
                                                    AND processing_until IS NOT NULL
                                                )
                                                OR
                                            (
                                                status <> 'PROCESSING'
                                                    AND processing_owner IS NULL
                                                    AND processing_until IS NULL
                                                )
                                            ),

                                    CONSTRAINT ck_notification_inbox_schedule
                                        CHECK (
                                            (
                                                status = 'PENDING'
                                                    AND next_attempt_at IS NOT NULL
                                                )
                                                OR
                                            (
                                                status <> 'PENDING'
                                                    AND next_attempt_at IS NULL
                                                )
                                            ),

                                    CONSTRAINT ck_notification_inbox_completion
                                        CHECK (
                                            (
                                                status IN ('SENT', 'DEAD', 'CANCELLED')
                                                    AND completed_at IS NOT NULL
                                                )
                                                OR
                                            (
                                                status IN ('PENDING', 'PROCESSING')
                                                    AND completed_at IS NULL
                                                )
                                            )
);

CREATE INDEX ix_notification_inbox_pending
    ON notification_inbox (next_attempt_at, received_at)
    WHERE status = 'PENDING';

CREATE INDEX ix_notification_inbox_processing
    ON notification_inbox (processing_until)
    WHERE status = 'PROCESSING';

CREATE INDEX ix_notification_inbox_completed
    ON notification_inbox (completed_at)
    WHERE completed_at IS NOT NULL;