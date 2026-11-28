-- V3 profile: append-only snapshots of preferences and personal context (PLAN-DATABASE §6.2, D-7).

CREATE TABLE profile_baseline_snapshot (
    id             UUID        NOT NULL,
    owner_id       UUID        NOT NULL,
    captured_at    TIMESTAMPTZ NOT NULL,
    reason         VARCHAR(24) NOT NULL,
    schema_version SMALLINT    NOT NULL,
    payload        JSONB       NOT NULL,
    CONSTRAINT pk_profile_baseline_snapshot PRIMARY KEY (id),
    CONSTRAINT fk_profile_baseline_snapshot_owner FOREIGN KEY (owner_id)
        REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_profile_baseline_snapshot_reason CHECK (reason IN ('ONBOARDING_COMPLETED', 'PROFILE_CHANGED')),
    CONSTRAINT ck_profile_baseline_snapshot_schema_version CHECK (schema_version > 0)
);
CREATE INDEX ix_profile_baseline_snapshot_owner_captured ON profile_baseline_snapshot (owner_id, captured_at DESC);
COMMENT ON TABLE profile_baseline_snapshot IS 'Module profile. Append-only baseline snapshots (preferences + personal context).';
