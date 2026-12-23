-- V30 fitness: the owner's fitness profile (project-instruction §6.5, BE-8.21): the training cadence today and the
-- target (session counts, not time), a self-assessed strength level, free-text rest days and optionally the goal and
-- node that plan the fitness journey. One row per owner, created on the first write. goal_id and node_id are logical
-- references into the goals module (no cross-module FK); GoalDeleted / GoalNodesDeleted clear them in the deleting
-- transaction. Sensitive data (§13): never logged, exported or shown on the dashboard. The onboarding height and
-- weight of the profile module are not read or copied here.

CREATE TABLE fitness_profile (
    id                        UUID          NOT NULL,
    owner_id                  UUID          NOT NULL,
    current_sessions_per_week SMALLINT,
    target_sessions_per_week  SMALLINT,
    self_assessed_strength    SMALLINT,
    rest_days                 VARCHAR(200),
    goal_id                   UUID,
    node_id                   UUID,
    notes                     VARCHAR(4000),
    created_at                TIMESTAMPTZ   NOT NULL,
    updated_at                TIMESTAMPTZ   NOT NULL,
    version                   BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT pk_fitness_profile PRIMARY KEY (id),
    CONSTRAINT fk_fitness_profile_owner FOREIGN KEY (owner_id) REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_fitness_profile_current_sessions CHECK (current_sessions_per_week BETWEEN 0 AND 14),
    CONSTRAINT ck_fitness_profile_target_sessions CHECK (target_sessions_per_week BETWEEN 1 AND 14),
    CONSTRAINT ck_fitness_profile_strength CHECK (self_assessed_strength BETWEEN 1 AND 5),
    CONSTRAINT ck_fitness_profile_node_needs_goal CHECK (node_id IS NULL OR goal_id IS NOT NULL)
);
CREATE UNIQUE INDEX ux_fitness_profile_owner ON fitness_profile (owner_id);
CREATE INDEX ix_fitness_profile_owner_goal ON fitness_profile (owner_id, goal_id);
COMMENT ON TABLE fitness_profile IS 'Module fitness. The owner''s training cadence (counts), rest days and fitness goal; one per owner. Sensitive.';
COMMENT ON COLUMN fitness_profile.target_sessions_per_week IS 'Cadence target as a count; planned time is a capacity time plan.';
COMMENT ON COLUMN fitness_profile.goal_id IS 'Logical reference to goal.id (goals module).';
COMMENT ON COLUMN fitness_profile.node_id IS 'Logical reference to goal_node.id of the profile''s goal.';
