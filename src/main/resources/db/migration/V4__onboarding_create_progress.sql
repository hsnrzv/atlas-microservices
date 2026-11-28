-- V4 onboarding: wizard state per owner and per step. Step data is stored by the owning modules.
-- PLAN-DATABASE §6.2 (onboarding).

CREATE TABLE onboarding_progress (
    owner_id     UUID        NOT NULL,
    status       VARCHAR(12) NOT NULL DEFAULT 'NOT_STARTED',
    completed_at TIMESTAMPTZ,
    reopened_at  TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL,
    updated_at   TIMESTAMPTZ NOT NULL,
    version      BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT pk_onboarding_progress PRIMARY KEY (owner_id),
    CONSTRAINT fk_onboarding_progress_owner FOREIGN KEY (owner_id)
        REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_onboarding_progress_status CHECK (status IN ('NOT_STARTED', 'IN_PROGRESS', 'COMPLETED')),
    CONSTRAINT ck_onboarding_progress_completed CHECK ((status = 'COMPLETED') = (completed_at IS NOT NULL))
);
COMMENT ON TABLE onboarding_progress IS 'Module onboarding. Wizard state per owner.';

CREATE TABLE onboarding_step (
    owner_id   UUID        NOT NULL,
    step_key   VARCHAR(40) NOT NULL,
    status     VARCHAR(12) NOT NULL DEFAULT 'NOT_STARTED',
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_onboarding_step PRIMARY KEY (owner_id, step_key),
    CONSTRAINT fk_onboarding_step_progress FOREIGN KEY (owner_id)
        REFERENCES onboarding_progress (owner_id) ON DELETE CASCADE,
    CONSTRAINT ck_onboarding_step_key CHECK (step_key ~ '^[a-z][a-z0-9-]*$'),
    CONSTRAINT ck_onboarding_step_status CHECK (status IN ('NOT_STARTED', 'COMPLETED', 'SKIPPED'))
);
COMMENT ON TABLE onboarding_step IS 'Module onboarding. Step state; the list of valid keys lives in code.';
