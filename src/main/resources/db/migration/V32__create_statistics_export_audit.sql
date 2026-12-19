CREATE TABLE statistics_export_audit
(
    id UUID PRIMARY KEY,

    institution_id UUID NOT NULL
        REFERENCES institutions(id),

    actor_user_id UUID NOT NULL
        REFERENCES users(id),

    exported_at TIMESTAMPTZ NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    export_type VARCHAR(40) NOT NULL,

    CONSTRAINT ck_statistics_export_type
        CHECK (
            export_type IN (
                'AGE_GROUP_CSV'
                )
            )
);

CREATE INDEX idx_statistics_export_institution_date
    ON statistics_export_audit (
                                institution_id,
                                exported_at DESC
        );

CREATE INDEX idx_statistics_export_actor_date
    ON statistics_export_audit (
                                actor_user_id,
                                exported_at DESC
        );