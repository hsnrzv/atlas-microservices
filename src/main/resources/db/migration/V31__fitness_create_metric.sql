-- V31 fitness: metrics the owner chooses to track (project-instruction §6.5, BE-8.22): body weight, height and body
-- measurements (kind BODY), strength, endurance and mobility values, each with a fitness-local unit, the direction the
-- owner wants it to move and an optional target. The dated measurements are in fitness_metric_entry (V32); progress
-- is derived from them, never stored, and nothing is inferred (no BMI, no "healthy range"). goal_id and node_id are
-- logical references into the goals module; GoalDeleted / GoalNodesDeleted clear them. Sensitive (§13).

CREATE TABLE fitness_metric (
    id           UUID           NOT NULL,
    owner_id     UUID           NOT NULL,
    name         VARCHAR(120)   NOT NULL,
    kind         VARCHAR(16)    NOT NULL,
    unit         VARCHAR(16)    NOT NULL,
    direction    VARCHAR(16)    NOT NULL,
    target_value NUMERIC(12,3),
    target_date  DATE,
    goal_id      UUID,
    node_id      UUID,
    notes        VARCHAR(4000),
    created_at   TIMESTAMPTZ    NOT NULL,
    updated_at   TIMESTAMPTZ    NOT NULL,
    version      BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT pk_fitness_metric PRIMARY KEY (id),
    CONSTRAINT uq_fitness_metric_owner_id_id UNIQUE (owner_id, id),
    CONSTRAINT fk_fitness_metric_owner FOREIGN KEY (owner_id) REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_fitness_metric_name_not_blank CHECK (length(btrim(name)) > 0),
    CONSTRAINT ck_fitness_metric_kind CHECK (kind IN ('BODY', 'STRENGTH', 'ENDURANCE', 'MOBILITY', 'OTHER')),
    CONSTRAINT ck_fitness_metric_unit CHECK (unit IN
        ('KG', 'LB', 'CM', 'IN', 'PERCENT', 'REPETITIONS', 'SECONDS', 'METERS')),
    CONSTRAINT ck_fitness_metric_direction CHECK (direction IN ('INCREASE', 'DECREASE', 'MAINTAIN')),
    CONSTRAINT ck_fitness_metric_target_value CHECK (target_value >= 0),
    CONSTRAINT ck_fitness_metric_node_needs_goal CHECK (node_id IS NULL OR goal_id IS NOT NULL)
);
CREATE UNIQUE INDEX ux_fitness_metric_owner_name ON fitness_metric (owner_id, lower(name));
CREATE INDEX ix_fitness_metric_owner_goal ON fitness_metric (owner_id, goal_id);
COMMENT ON TABLE fitness_metric IS 'Module fitness. A metric the owner tracks with a unit, direction and optional target. Sensitive.';
COMMENT ON COLUMN fitness_metric.unit IS 'Fitness-local unit; cannot change once the metric has entries; never converted.';
COMMENT ON COLUMN fitness_metric.goal_id IS 'Logical reference to goal.id (goals module).';
COMMENT ON COLUMN fitness_metric.node_id IS 'Logical reference to goal_node.id of the metric''s goal.';
