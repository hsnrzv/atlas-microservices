-- V10 goals: links between goals of the same owner and the append-only change log (PLAN-DATABASE §6.2).

CREATE TABLE goal_link (
    id             UUID         NOT NULL,
    owner_id       UUID         NOT NULL,
    source_goal_id UUID         NOT NULL,
    target_goal_id UUID         NOT NULL,
    link_type      VARCHAR(14)  NOT NULL,
    description    VARCHAR(500),
    effective_from DATE,
    effective_to   DATE,
    created_at     TIMESTAMPTZ  NOT NULL,
    updated_at     TIMESTAMPTZ  NOT NULL,
    version        BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_goal_link PRIMARY KEY (id),
    CONSTRAINT fk_goal_link_owner FOREIGN KEY (owner_id) REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT fk_goal_link_source FOREIGN KEY (owner_id, source_goal_id)
        REFERENCES goal (owner_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_goal_link_target FOREIGN KEY (owner_id, target_goal_id)
        REFERENCES goal (owner_id, id) ON DELETE CASCADE,
    CONSTRAINT uq_goal_link_source_target_type UNIQUE (source_goal_id, target_goal_id, link_type),
    CONSTRAINT ck_goal_link_not_self CHECK (source_goal_id <> target_goal_id),
    CONSTRAINT ck_goal_link_type
        CHECK (link_type IN ('SUPPORTS', 'DEPENDS_ON', 'CONFLICTS_WITH', 'AFFECTS', 'RELATED_TO')),
    CONSTRAINT ck_goal_link_period CHECK (effective_from IS NULL OR effective_to IS NULL
        OR effective_from <= effective_to)
);
CREATE INDEX ix_goal_link_owner_source ON goal_link (owner_id, source_goal_id);
CREATE INDEX ix_goal_link_target ON goal_link (owner_id, target_goal_id);
COMMENT ON TABLE goal_link IS 'Module goals. Typed link between two goals of the same owner.';

CREATE TABLE goal_change_log (
    id             UUID        NOT NULL,
    goal_id        UUID        NOT NULL,
    node_id        UUID,
    change_type    VARCHAR(40) NOT NULL,
    details        JSONB,
    actor_owner_id UUID,
    occurred_at    TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_goal_change_log PRIMARY KEY (id),
    CONSTRAINT fk_goal_change_log_goal FOREIGN KEY (goal_id) REFERENCES goal (id) ON DELETE CASCADE,
    CONSTRAINT ck_goal_change_log_type CHECK (change_type ~ '^[A-Z][A-Z_]*$')
);
CREATE INDEX ix_goal_change_log_goal_time ON goal_change_log (goal_id, occurred_at DESC);
COMMENT ON TABLE goal_change_log IS 'Module goals. Append-only history of structured goal changes (never note text).';
COMMENT ON COLUMN goal_change_log.node_id IS 'No FK: history survives node deletion.';
COMMENT ON COLUMN goal_change_log.actor_owner_id IS 'The owner who made the change; null for system changes.';
