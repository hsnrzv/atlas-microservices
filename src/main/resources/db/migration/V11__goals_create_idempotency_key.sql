-- V11 goals: Idempotency-Key store for POST /goals and node completion (API-CONTRACT §8, PLAN-DATABASE §6.2).

CREATE TABLE goal_idempotency_key (
    owner_id        UUID         NOT NULL,
    endpoint        VARCHAR(100) NOT NULL,
    idempotency_key UUID         NOT NULL,
    request_hash    VARCHAR(64)  NOT NULL,
    state           VARCHAR(11)  NOT NULL,
    response_status SMALLINT,
    response_body   JSONB,
    resource_id     UUID,
    created_at      TIMESTAMPTZ  NOT NULL,
    expires_at      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_goal_idempotency_key PRIMARY KEY (owner_id, endpoint, idempotency_key),
    CONSTRAINT fk_goal_idempotency_key_owner FOREIGN KEY (owner_id)
        REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_goal_idempotency_key_state CHECK (state IN ('IN_PROGRESS', 'COMPLETED')),
    CONSTRAINT ck_goal_idempotency_key_completed
        CHECK ((state = 'COMPLETED') = (response_status IS NOT NULL)),
    CONSTRAINT ck_goal_idempotency_key_hash CHECK (request_hash ~ '^[0-9a-f]{64}$')
);
CREATE INDEX ix_goal_idempotency_key_expires ON goal_idempotency_key (expires_at);
COMMENT ON TABLE goal_idempotency_key IS 'Module goals. Idempotency keys (24 h lifetime) with the stored response.';
