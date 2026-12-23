-- V80 hobbies: hobbies the owner practises and wants to improve (project-instruction §6.8, BE-8.11), with priority,
-- status, desired outcome, an optional target level (1-5) and cadence target (sessions per week, a count, not time).
-- goal_id and node_id are logical references into the goals module; GoalDeleted / GoalNodesDeleted clear them in the
-- deleting transaction. Planned weekly time is a capacity time plan on the goal; money is finance (no money here).

CREATE TABLE hobby (
    id                       UUID          NOT NULL,
    owner_id                 UUID          NOT NULL,
    name                     VARCHAR(120)  NOT NULL,
    priority                 SMALLINT      NOT NULL,
    status                   VARCHAR(16)   NOT NULL,
    desired_outcome          VARCHAR(500),
    target_level             SMALLINT,
    target_sessions_per_week SMALLINT,
    time_windows             VARCHAR(500),
    goal_id                  UUID,
    node_id                  UUID,
    notes                    VARCHAR(4000),
    created_at               TIMESTAMPTZ   NOT NULL,
    updated_at               TIMESTAMPTZ   NOT NULL,
    version                  BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT pk_hobby PRIMARY KEY (id),
    CONSTRAINT uq_hobby_owner_id_id UNIQUE (owner_id, id),
    CONSTRAINT fk_hobby_owner FOREIGN KEY (owner_id) REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_hobby_name_not_blank CHECK (length(btrim(name)) > 0),
    CONSTRAINT ck_hobby_priority CHECK (priority BETWEEN 1 AND 5),
    CONSTRAINT ck_hobby_status CHECK (status IN ('ACTIVE', 'PAUSED', 'STOPPED')),
    CONSTRAINT ck_hobby_target_level CHECK (target_level BETWEEN 1 AND 5),
    CONSTRAINT ck_hobby_target_sessions CHECK (target_sessions_per_week BETWEEN 1 AND 14),
    CONSTRAINT ck_hobby_node_needs_goal CHECK (node_id IS NULL OR goal_id IS NOT NULL)
);
CREATE UNIQUE INDEX ux_hobby_owner_name ON hobby (owner_id, lower(name));
CREATE INDEX ix_hobby_owner_goal ON hobby (owner_id, goal_id);
COMMENT ON TABLE hobby IS 'Module hobbies. A hobby the owner practises, with priority, status, target level and cadence; stores no money.';
COMMENT ON COLUMN hobby.target_sessions_per_week IS 'Cadence target as a count of sessions; planned time is a capacity time plan on the goal.';
COMMENT ON COLUMN hobby.time_windows IS 'Free text, e.g. weekday evenings; never scheduled.';
COMMENT ON COLUMN hobby.goal_id IS 'Logical reference to goal.id (goals module).';
COMMENT ON COLUMN hobby.node_id IS 'Logical reference to goal_node.id of the hobby''s goal.';
