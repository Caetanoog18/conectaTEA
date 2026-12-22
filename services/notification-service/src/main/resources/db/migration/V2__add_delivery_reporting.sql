ALTER TABLE notification_inbox
    ADD COLUMN reported_at TIMESTAMPTZ,
    ADD COLUMN report_attempts INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN report_after TIMESTAMPTZ NOT NULL
        DEFAULT CURRENT_TIMESTAMP;

ALTER TABLE notification_inbox
    ADD CONSTRAINT ck_notification_report_attempts
        CHECK (report_attempts >= 0);

ALTER TABLE notification_inbox
    ADD CONSTRAINT ck_notification_reported
        CHECK (
            reported_at IS NULL
                OR status IN ('SENT', 'DEAD', 'CANCELLED')
            );

CREATE INDEX ix_notification_inbox_reporting
    ON notification_inbox (report_after, completed_at)
    WHERE reported_at IS NULL
      AND status IN ('SENT', 'DEAD', 'CANCELLED');