-- V8 goals: same-goal node dependencies and lock overrides (PLAN-DATABASE §6.4, §8.2).

CREATE TABLE goal_node_dependency (
    id                   UUID        NOT NULL,
    goal_id              UUID        NOT NULL,
    prerequisite_node_id UUID        NOT NULL,
    dependent_node_id    UUID        NOT NULL,
    created_at           TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_goal_node_dependency PRIMARY KEY (id),
    CONSTRAINT fk_goal_node_dependency_prerequisite FOREIGN KEY (goal_id, prerequisite_node_id)
        REFERENCES goal_node (goal_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_goal_node_dependency_dependent FOREIGN KEY (goal_id, dependent_node_id)
        REFERENCES goal_node (goal_id, id) ON DELETE CASCADE,
    CONSTRAINT uq_goal_node_dependency_pair UNIQUE (prerequisite_node_id, dependent_node_id),
    CONSTRAINT ck_goal_node_dependency_not_self CHECK (prerequisite_node_id <> dependent_node_id)
);
CREATE INDEX ix_goal_node_dependency_goal ON goal_node_dependency (goal_id, prerequisite_node_id);
CREATE INDEX ix_goal_node_dependency_dependent ON goal_node_dependency (goal_id, dependent_node_id);
COMMENT ON TABLE goal_node_dependency IS 'Module goals. Prerequisite -> dependent edge inside one goal; cycles are rejected by the application.';

CREATE TABLE goal_lock_override (
    id         UUID        NOT NULL,
    goal_id    UUID        NOT NULL,
    node_id    UUID        NOT NULL,
    reason     TEXT        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    CONSTRAINT pk_goal_lock_override PRIMARY KEY (id),
    CONSTRAINT fk_goal_lock_override_node FOREIGN KEY (goal_id, node_id)
        REFERENCES goal_node (goal_id, id) ON DELETE CASCADE,
    CONSTRAINT ck_goal_lock_override_reason CHECK (length(btrim(reason)) BETWEEN 1 AND 1000),
    CONSTRAINT ck_goal_lock_override_revoked CHECK (revoked_at IS NULL OR revoked_at >= created_at)
);
CREATE UNIQUE INDEX ux_goal_lock_override_active ON goal_lock_override (node_id) WHERE revoked_at IS NULL;
CREATE INDEX ix_goal_lock_override_goal ON goal_lock_override (goal_id, node_id);
COMMENT ON TABLE goal_lock_override IS 'Module goals. Manual unlock of a locked node with a reason; revoked rows are kept.';
