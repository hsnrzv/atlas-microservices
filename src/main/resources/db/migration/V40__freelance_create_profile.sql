-- V40 freelance: the owner's side-business profile (project-instruction §6.6, BE-8.31): the target monthly side
-- income and the date to reach it, how many and which kinds of projects the owner wants, and optionally the goal
-- (and node) that plans the side business. One row per owner, created on the first write. The target is what the
-- owner entered; current and expected side income live in finance (baseline income kind FREELANCE, INCOME goal
-- impacts) and are never copied here. goal_id and node_id are logical references into the goals module; the
-- GoalDeleted / GoalNodesDeleted events clear them in the deleting transaction.

CREATE TABLE freelance_profile (
    id                              UUID          NOT NULL,
    owner_id                        UUID          NOT NULL,
    target_monthly_income_amount    NUMERIC(19,4),
    target_monthly_income_currency  VARCHAR(3),
    target_date                     DATE,
    desired_project_count           SMALLINT,
    desired_project_types           VARCHAR(500),
    goal_id                         UUID,
    node_id                         UUID,
    notes                           VARCHAR(4000),
    created_at                      TIMESTAMPTZ   NOT NULL,
    updated_at                      TIMESTAMPTZ   NOT NULL,
    version                         BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT pk_freelance_profile PRIMARY KEY (id),
    CONSTRAINT fk_freelance_profile_owner FOREIGN KEY (owner_id) REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_freelance_profile_target_income CHECK (
        (target_monthly_income_amount IS NULL) = (target_monthly_income_currency IS NULL)
        AND (target_monthly_income_amount IS NULL OR target_monthly_income_amount >= 0)),
    CONSTRAINT ck_freelance_profile_target_income_currency CHECK (target_monthly_income_currency ~ '^[A-Z]{3}$'),
    CONSTRAINT ck_freelance_profile_project_count CHECK (desired_project_count BETWEEN 1 AND 100),
    CONSTRAINT ck_freelance_profile_project_types_not_blank CHECK (length(btrim(desired_project_types)) > 0),
    CONSTRAINT ck_freelance_profile_node_needs_goal CHECK (node_id IS NULL OR goal_id IS NOT NULL)
);
CREATE UNIQUE INDEX ux_freelance_profile_owner ON freelance_profile (owner_id);
CREATE INDEX ix_freelance_profile_owner_goal ON freelance_profile (owner_id, goal_id);
COMMENT ON TABLE freelance_profile IS 'Module freelance. The owner''s side-business target income and desired projects; one per owner.';
COMMENT ON COLUMN freelance_profile.target_monthly_income_amount IS 'Target monthly side income as entered; current and expected income live in finance.';
COMMENT ON COLUMN freelance_profile.goal_id IS 'Logical reference to goal.id (goals module).';
COMMENT ON COLUMN freelance_profile.node_id IS 'Logical reference to goal_node.id of the profile''s goal.';
