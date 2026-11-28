-- V9 goals: rewards (UI: Milestone Awards) and notes (PLAN-DATABASE §6.2).

CREATE TABLE goal_reward (
    id          UUID         NOT NULL,
    goal_id     UUID         NOT NULL,
    node_id     UUID,
    description VARCHAR(500) NOT NULL,
    status      VARCHAR(8)   NOT NULL DEFAULT 'PLANNED',
    earned_at   TIMESTAMPTZ,
    redeemed_at TIMESTAMPTZ,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,
    version     BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_goal_reward PRIMARY KEY (id),
    CONSTRAINT fk_goal_reward_goal FOREIGN KEY (goal_id) REFERENCES goal (id) ON DELETE CASCADE,
    CONSTRAINT fk_goal_reward_node FOREIGN KEY (goal_id, node_id)
        REFERENCES goal_node (goal_id, id) ON DELETE CASCADE,
    CONSTRAINT ck_goal_reward_description_not_blank CHECK (length(btrim(description)) > 0),
    CONSTRAINT ck_goal_reward_status CHECK (status IN ('PLANNED', 'EARNED', 'REDEEMED')),
    CONSTRAINT ck_goal_reward_timestamps CHECK (
        (status = 'PLANNED' AND earned_at IS NULL AND redeemed_at IS NULL)
        OR (status = 'EARNED' AND earned_at IS NOT NULL AND redeemed_at IS NULL)
        OR (status = 'REDEEMED' AND earned_at IS NOT NULL AND redeemed_at IS NOT NULL))
);
CREATE UNIQUE INDEX ux_goal_reward_goal_level ON goal_reward (goal_id) WHERE node_id IS NULL;
CREATE UNIQUE INDEX ux_goal_reward_node ON goal_reward (node_id) WHERE node_id IS NOT NULL;
CREATE INDEX ix_goal_reward_goal_node ON goal_reward (goal_id, node_id);
COMMENT ON TABLE goal_reward IS 'Module goals. One reward per goal (node_id null) or per node.';

CREATE TABLE goal_note (
    id         UUID        NOT NULL,
    goal_id    UUID        NOT NULL,
    node_id    UUID,
    body       TEXT        NOT NULL,
    format     VARCHAR(8)  NOT NULL DEFAULT 'PLAIN',
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version    BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT pk_goal_note PRIMARY KEY (id),
    CONSTRAINT fk_goal_note_goal FOREIGN KEY (goal_id) REFERENCES goal (id) ON DELETE CASCADE,
    CONSTRAINT fk_goal_note_node FOREIGN KEY (goal_id, node_id)
        REFERENCES goal_node (goal_id, id) ON DELETE CASCADE,
    CONSTRAINT ck_goal_note_body CHECK (length(btrim(body)) > 0 AND length(body) <= 20000),
    CONSTRAINT ck_goal_note_format CHECK (format IN ('PLAIN', 'MARKDOWN'))
);
CREATE INDEX ix_goal_note_goal_node ON goal_note (goal_id, node_id, created_at);
COMMENT ON TABLE goal_note IS 'Module goals. Free-text notes on a goal (node_id null) or a node; Markdown stored raw.';
