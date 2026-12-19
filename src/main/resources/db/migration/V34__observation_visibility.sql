ALTER TABLE observations
    ADD COLUMN medical_note BOOLEAN;

UPDATE observations o
SET medical_note = (u.role = 'PHYSICIAN')
    FROM users u
WHERE u.id = o.author_user_id;

ALTER TABLE observations
    ALTER COLUMN medical_note SET NOT NULL;

CREATE TABLE observation_audience
(
    observation_id UUID NOT NULL,

    viewer_role VARCHAR(40) NOT NULL,

    PRIMARY KEY (
                 observation_id,
                 viewer_role
        ),

    CONSTRAINT fk_observation_audience_observation
        FOREIGN KEY (observation_id)
            REFERENCES observations(id)
            ON DELETE CASCADE,

    CONSTRAINT ck_observation_audience_role
        CHECK (
            viewer_role IN (
                            'TEACHER',
                            'AEE_TEACHER',
                            'PSYCHOLOGIST',
                            'PEDAGOGICAL_COORDINATOR',
                            'PHYSICIAN'
                )
            )
);

CREATE INDEX idx_observation_audience_role
    ON observation_audience (
                             viewer_role,
                             observation_id
        );

CREATE INDEX idx_observations_visibility
    ON observations (
                     student_id,
                     medical_note,
                     occurred_at DESC,
                     id DESC
        );