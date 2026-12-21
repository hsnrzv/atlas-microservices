-- V19 capacity: planned weekly time per goal and node (PLAN-DATABASE §6.3, BE-6.12). goal_id and node_id are logical
-- references into the goals module (no cross-module FK); the goals module's GoalDeleted / GoalNodesDeleted events
-- remove the plan or its node entries in the deleting transaction. The root row carries the version of the whole
-- plan and is created lazily on the first write; a PUT replaces all entries.

CREATE TABLE capacity_goal_plan (
    goal_id    UUID        NOT NULL,
    owner_id   UUID        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version    BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT pk_capacity_goal_plan PRIMARY KEY (goal_id),
    CONSTRAINT fk_capacity_goal_plan_owner FOREIGN KEY (owner_id)
        REFERENCES profile_app_user (id) ON DELETE RESTRICT
);
CREATE INDEX ix_capacity_goal_plan_owner ON capacity_goal_plan (owner_id);
COMMENT ON TABLE capacity_goal_plan IS 'Module capacity. Time plan aggregate root of a goal (version of all entries); goal_id is a logical reference.';

CREATE TABLE capacity_time_plan (
    id               UUID    NOT NULL,
    goal_id          UUID    NOT NULL,
    node_id          UUID,
    minutes_per_week INTEGER NOT NULL,
    period_from      DATE    NOT NULL,
    period_to        DATE,
    notes            TEXT,
    CONSTRAINT pk_capacity_time_plan PRIMARY KEY (id),
    CONSTRAINT fk_capacity_time_plan_goal_plan FOREIGN KEY (goal_id)
        REFERENCES capacity_goal_plan (goal_id) ON DELETE CASCADE,
    CONSTRAINT ck_capacity_time_plan_minutes CHECK (minutes_per_week BETWEEN 1 AND 10080),
    CONSTRAINT ck_capacity_time_plan_period CHECK (period_to >= period_from),
    CONSTRAINT ck_capacity_time_plan_notes_length CHECK (length(notes) <= 2000)
);
CREATE INDEX ix_capacity_time_plan_goal ON capacity_time_plan (goal_id);
COMMENT ON TABLE capacity_time_plan IS 'Module capacity. Planned minutes per week for a goal (node_id NULL) or one of its nodes from period_from to period_to (open-ended if NULL).';
COMMENT ON COLUMN capacity_time_plan.node_id IS 'Logical reference to goal_node.id of the plan''s goal; NULL plans time for the goal as a whole.';
