CREATE TABLE job_activity (
    activity_id         UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    job_id              UUID        NOT NULL REFERENCES job (job_id),
    from_status         VARCHAR(50) NOT NULL,
    to_status           VARCHAR(50) NOT NULL,
    changed_by_user_id  UUID        NOT NULL REFERENCES app_user (user_id),
    changed_at          TIMESTAMP   NOT NULL,
    reason              TEXT
);

CREATE INDEX idx_job_activity_job_id ON job_activity (job_id);
CREATE INDEX idx_job_activity_changed_at ON job_activity (job_id, changed_at DESC);
