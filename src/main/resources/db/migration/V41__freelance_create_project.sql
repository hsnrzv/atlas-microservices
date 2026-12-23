-- V41 freelance: side-business projects (project-instruction §6.6, BE-8.32): the pipeline from lead to completed or
-- lost, a free-text client label and kind, expected dates and an estimated value. The estimated value is information
-- only (O-4): expected and actual income are finance INCOME goal impacts, never this column. closed_on is set exactly
-- for COMPLETED and LOST projects. goal_id and node_id are logical references into the goals module; GoalDeleted /
-- GoalNodesDeleted clear them in the deleting transaction.

CREATE TABLE freelance_project (
    id                       UUID          NOT NULL,
    owner_id                 UUID          NOT NULL,
    name                     VARCHAR(160)  NOT NULL,
    client_label             VARCHAR(160),
    kind                     VARCHAR(120),
    stage                    VARCHAR(16)   NOT NULL,
    closed_on                DATE,
    estimated_value_amount   NUMERIC(19,4),
    estimated_value_currency VARCHAR(3),
    expected_start           DATE,
    expected_end             DATE,
    goal_id                  UUID,
    node_id                  UUID,
    notes                    VARCHAR(4000),
    created_at               TIMESTAMPTZ   NOT NULL,
    updated_at               TIMESTAMPTZ   NOT NULL,
    version                  BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT pk_freelance_project PRIMARY KEY (id),
    CONSTRAINT uq_freelance_project_owner_id_id UNIQUE (owner_id, id),
    CONSTRAINT fk_freelance_project_owner FOREIGN KEY (owner_id) REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_freelance_project_name_not_blank CHECK (length(btrim(name)) > 0),
    CONSTRAINT ck_freelance_project_stage CHECK (stage IN
        ('LEAD', 'PROPOSED', 'ACTIVE', 'PAUSED', 'COMPLETED', 'LOST')),
    CONSTRAINT ck_freelance_project_closed_on CHECK ((stage IN ('COMPLETED', 'LOST')) = (closed_on IS NOT NULL)),
    CONSTRAINT ck_freelance_project_estimated_value CHECK (
        (estimated_value_amount IS NULL) = (estimated_value_currency IS NULL)
        AND (estimated_value_amount IS NULL OR estimated_value_amount >= 0)),
    CONSTRAINT ck_freelance_project_estimated_value_currency CHECK (estimated_value_currency ~ '^[A-Z]{3}$'),
    CONSTRAINT ck_freelance_project_dates CHECK (expected_end >= expected_start),
    CONSTRAINT ck_freelance_project_node_needs_goal CHECK (node_id IS NULL OR goal_id IS NOT NULL)
);
CREATE INDEX ix_freelance_project_owner_stage ON freelance_project (owner_id, stage);
CREATE INDEX ix_freelance_project_owner_goal ON freelance_project (owner_id, goal_id);
COMMENT ON TABLE freelance_project IS 'Module freelance. A side-business project in the owner''s pipeline (lead to completed or lost).';
COMMENT ON COLUMN freelance_project.client_label IS 'Free-text client label as entered; no client data is kept.';
COMMENT ON COLUMN freelance_project.estimated_value_amount IS 'Estimated value as entered; information only, never part of income totals or finance.';
COMMENT ON COLUMN freelance_project.goal_id IS 'Logical reference to goal.id (goals module).';
COMMENT ON COLUMN freelance_project.node_id IS 'Logical reference to goal_node.id of the project''s goal.';
