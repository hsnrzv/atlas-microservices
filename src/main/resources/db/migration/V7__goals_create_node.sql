-- V7 goals: the goal-node tree (UI: Waypoint = MILESTONE/CHECKPOINT, Step = TASK). PLAN-DATABASE §6.4.

CREATE TABLE goal_node (
    id                      UUID          NOT NULL,
    goal_id                 UUID          NOT NULL,
    parent_id               UUID,
    node_type               VARCHAR(10)   NOT NULL,
    title                   VARCHAR(200)  NOT NULL,
    outcome                 TEXT,
    description             TEXT,
    status                  VARCHAR(12)   NOT NULL DEFAULT 'NOT_STARTED',
    start_date              DATE,
    start_date_precision    VARCHAR(12),
    due_date                DATE,
    due_date_precision      VARCHAR(12),
    effort_estimate_minutes INTEGER,
    progress_weight         NUMERIC(7, 3) NOT NULL DEFAULT 1,
    progress_policy         VARCHAR(8)    NOT NULL DEFAULT 'DERIVED',
    manual_progress_percent NUMERIC(4, 1),
    unlock_condition        VARCHAR(3)    NOT NULL DEFAULT 'ALL',
    sort_order              INTEGER       NOT NULL,
    completed_at            TIMESTAMPTZ,
    created_at              TIMESTAMPTZ   NOT NULL,
    updated_at              TIMESTAMPTZ   NOT NULL,
    version                 BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT pk_goal_node PRIMARY KEY (id),
    CONSTRAINT uq_goal_node_goal_id_id UNIQUE (goal_id, id),
    CONSTRAINT fk_goal_node_goal FOREIGN KEY (goal_id) REFERENCES goal (id) ON DELETE CASCADE,
    CONSTRAINT fk_goal_node_parent FOREIGN KEY (goal_id, parent_id)
        REFERENCES goal_node (goal_id, id) ON DELETE CASCADE,
    CONSTRAINT ck_goal_node_not_own_parent CHECK (parent_id <> id),
    CONSTRAINT ck_goal_node_title_not_blank CHECK (length(btrim(title)) > 0),
    CONSTRAINT ck_goal_node_outcome_length CHECK (length(outcome) <= 2000),
    CONSTRAINT ck_goal_node_description_length CHECK (length(description) <= 2000),
    CONSTRAINT ck_goal_node_type CHECK (node_type IN ('MILESTONE', 'TASK', 'CHECKPOINT')),
    CONSTRAINT ck_goal_node_status
        CHECK (status IN ('NOT_STARTED', 'IN_PROGRESS', 'COMPLETED', 'SKIPPED', 'CANCELLED')),
    CONSTRAINT ck_goal_node_completed CHECK ((status = 'COMPLETED') = (completed_at IS NOT NULL)),
    CONSTRAINT ck_goal_node_weight CHECK (progress_weight > 0),
    CONSTRAINT ck_goal_node_progress_policy CHECK (progress_policy IN ('DERIVED', 'MANUAL')),
    CONSTRAINT ck_goal_node_manual_progress CHECK (manual_progress_percent IS NULL
        OR (progress_policy = 'MANUAL' AND manual_progress_percent BETWEEN 0 AND 100)),
    CONSTRAINT ck_goal_node_effort CHECK (effort_estimate_minutes >= 0),
    CONSTRAINT ck_goal_node_unlock_condition CHECK (unlock_condition IN ('ALL', 'ANY')),
    CONSTRAINT ck_goal_node_start_precision CHECK ((start_date IS NULL) = (start_date_precision IS NULL)),
    CONSTRAINT ck_goal_node_start_date_normalised CHECK (
        start_date_precision IS NULL
        OR start_date_precision IN ('DAY', 'APPROXIMATE')
        OR (start_date_precision = 'MONTH' AND extract(DAY FROM start_date) = 1)
        OR (start_date_precision = 'QUARTER' AND extract(DAY FROM start_date) = 1
            AND extract(MONTH FROM start_date) IN (1, 4, 7, 10))
        OR (start_date_precision = 'YEAR' AND extract(DAY FROM start_date) = 1
            AND extract(MONTH FROM start_date) = 1)),
    CONSTRAINT ck_goal_node_due_precision CHECK ((due_date IS NULL) = (due_date_precision IS NULL)),
    CONSTRAINT ck_goal_node_due_date_normalised CHECK (
        due_date_precision IS NULL
        OR due_date_precision IN ('DAY', 'APPROXIMATE')
        OR (due_date_precision = 'MONTH' AND extract(DAY FROM due_date) = 1)
        OR (due_date_precision = 'QUARTER' AND extract(DAY FROM due_date) = 1
            AND extract(MONTH FROM due_date) IN (1, 4, 7, 10))
        OR (due_date_precision = 'YEAR' AND extract(DAY FROM due_date) = 1
            AND extract(MONTH FROM due_date) = 1)),
    CONSTRAINT ck_goal_node_date_order CHECK (start_date IS NULL OR due_date IS NULL OR start_date <= due_date)
);
CREATE INDEX ix_goal_node_tree ON goal_node (goal_id, parent_id, sort_order);
CREATE INDEX ix_goal_node_due_date ON goal_node (goal_id, due_date) WHERE due_date IS NOT NULL;
COMMENT ON TABLE goal_node IS 'Module goals. Goal tree node; deleting a node deletes its subtree.';
COMMENT ON COLUMN goal_node.effort_estimate_minutes IS 'Total estimated effort in minutes.';
COMMENT ON COLUMN goal_node.progress_weight IS 'Weight in the parent progress roll-up (> 0, default 1).';
