-- V110 trading learning: study topics (project-instruction §6.7, BE-8.61) with one current self-assessed level (1-5,
-- no history; phase-8 O-7). goal_id and node_id are logical references into the goals module; GoalDeleted /
-- GoalNodesDeleted clear them in the deleting transaction. Nothing is fetched, priced or recommended.

CREATE TABLE trading_topic (
    id                  UUID          NOT NULL,
    owner_id            UUID          NOT NULL,
    name                VARCHAR(120)  NOT NULL,
    area                VARCHAR(24)   NOT NULL,
    status              VARCHAR(16)   NOT NULL,
    self_assessed_level SMALLINT,
    goal_id             UUID,
    node_id             UUID,
    notes               VARCHAR(4000),
    created_at          TIMESTAMPTZ   NOT NULL,
    updated_at          TIMESTAMPTZ   NOT NULL,
    version             BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT pk_trading_topic PRIMARY KEY (id),
    CONSTRAINT uq_trading_topic_owner_id_id UNIQUE (owner_id, id),
    CONSTRAINT fk_trading_topic_owner FOREIGN KEY (owner_id) REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_trading_topic_name_not_blank CHECK (length(btrim(name)) > 0),
    CONSTRAINT ck_trading_topic_area CHECK (area IN ('TECHNICAL_ANALYSIS', 'FUNDAMENTAL_ANALYSIS', 'MACRO',
        'RISK_MANAGEMENT', 'PSYCHOLOGY', 'ROUTINE_AND_REVIEW', 'OTHER')),
    CONSTRAINT ck_trading_topic_status CHECK (status IN ('TO_LEARN', 'LEARNING', 'PRACTISING', 'DONE')),
    CONSTRAINT ck_trading_topic_level CHECK (self_assessed_level BETWEEN 1 AND 5),
    CONSTRAINT ck_trading_topic_node_needs_goal CHECK (node_id IS NULL OR goal_id IS NOT NULL)
);
CREATE UNIQUE INDEX ux_trading_topic_owner_name ON trading_topic (owner_id, lower(name));
CREATE INDEX ix_trading_topic_owner_goal ON trading_topic (owner_id, goal_id);
COMMENT ON TABLE trading_topic IS 'Module tradinglearning. A trading topic the owner studies, with one self-assessed level (1-5).';
COMMENT ON COLUMN trading_topic.goal_id IS 'Logical reference to goal.id (goals module).';
COMMENT ON COLUMN trading_topic.node_id IS 'Logical reference to goal_node.id of the topic''s goal.';
