-- V6 goals: the Goal aggregate root (UI: Destination) and its Life Dimension assignments.
-- PLAN-DATABASE §6.2 and §6.4.

CREATE TABLE goal (
    id                             UUID         NOT NULL,
    owner_id                       UUID         NOT NULL,
    title                          VARCHAR(200) NOT NULL,
    outcome                        TEXT,
    description                    TEXT,
    status                         VARCHAR(10)  NOT NULL DEFAULT 'DRAFT',
    status_before_archive          VARCHAR(10),
    priority                       VARCHAR(6),
    start_date                     DATE,
    start_date_precision           VARCHAR(12),
    target_date                    DATE,
    target_date_precision          VARCHAR(12),
    expected_weekly_effort_minutes INTEGER,
    progress_policy                VARCHAR(8)   NOT NULL DEFAULT 'DERIVED',
    manual_progress_percent        NUMERIC(4, 1),
    completed_at                   TIMESTAMPTZ,
    archived_at                    TIMESTAMPTZ,
    created_at                     TIMESTAMPTZ  NOT NULL,
    updated_at                     TIMESTAMPTZ  NOT NULL,
    version                        BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_goal PRIMARY KEY (id),
    CONSTRAINT uq_goal_owner_id_id UNIQUE (owner_id, id),
    CONSTRAINT fk_goal_owner FOREIGN KEY (owner_id) REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_goal_title_not_blank CHECK (length(btrim(title)) > 0),
    CONSTRAINT ck_goal_outcome_length CHECK (length(outcome) <= 2000),
    CONSTRAINT ck_goal_description_length CHECK (length(description) <= 2000),
    CONSTRAINT ck_goal_status CHECK (status IN ('DRAFT', 'ACTIVE', 'PAUSED', 'COMPLETED', 'ARCHIVED')),
    CONSTRAINT ck_goal_status_before_archive
        CHECK (status_before_archive IN ('DRAFT', 'ACTIVE', 'PAUSED', 'COMPLETED')),
    CONSTRAINT ck_goal_archived CHECK ((status = 'ARCHIVED') = (archived_at IS NOT NULL)),
    CONSTRAINT ck_goal_archived_previous_status CHECK ((status = 'ARCHIVED') = (status_before_archive IS NOT NULL)),
    CONSTRAINT ck_goal_completed CHECK (status <> 'COMPLETED' OR completed_at IS NOT NULL),
    CONSTRAINT ck_goal_priority CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH')),
    CONSTRAINT ck_goal_effort CHECK (expected_weekly_effort_minutes BETWEEN 0 AND 10080),
    CONSTRAINT ck_goal_progress_policy CHECK (progress_policy IN ('DERIVED', 'MANUAL')),
    CONSTRAINT ck_goal_manual_progress CHECK (manual_progress_percent IS NULL
        OR (progress_policy = 'MANUAL' AND manual_progress_percent BETWEEN 0 AND 100)),
    CONSTRAINT ck_goal_start_date_precision CHECK ((start_date IS NULL) = (start_date_precision IS NULL)),
    CONSTRAINT ck_goal_start_date_normalised CHECK (
        start_date_precision IS NULL
        OR start_date_precision IN ('DAY', 'APPROXIMATE')
        OR (start_date_precision = 'MONTH' AND extract(DAY FROM start_date) = 1)
        OR (start_date_precision = 'QUARTER' AND extract(DAY FROM start_date) = 1
            AND extract(MONTH FROM start_date) IN (1, 4, 7, 10))
        OR (start_date_precision = 'YEAR' AND extract(DAY FROM start_date) = 1
            AND extract(MONTH FROM start_date) = 1)),
    CONSTRAINT ck_goal_target_date_precision CHECK ((target_date IS NULL) = (target_date_precision IS NULL)),
    CONSTRAINT ck_goal_target_date_normalised CHECK (
        target_date_precision IS NULL
        OR target_date_precision IN ('DAY', 'APPROXIMATE')
        OR (target_date_precision = 'MONTH' AND extract(DAY FROM target_date) = 1)
        OR (target_date_precision = 'QUARTER' AND extract(DAY FROM target_date) = 1
            AND extract(MONTH FROM target_date) IN (1, 4, 7, 10))
        OR (target_date_precision = 'YEAR' AND extract(DAY FROM target_date) = 1
            AND extract(MONTH FROM target_date) = 1)),
    CONSTRAINT ck_goal_date_order CHECK (start_date IS NULL OR target_date IS NULL OR start_date <= target_date)
);
CREATE INDEX ix_goal_owner_status ON goal (owner_id, status);
CREATE INDEX ix_goal_owner_target_date ON goal (owner_id, target_date);
COMMENT ON TABLE goal IS 'Module goals. Goal aggregate root (UI: Destination).';
COMMENT ON COLUMN goal.expected_weekly_effort_minutes IS 'Minutes per week.';

CREATE TABLE goal_ikigai_area (
    goal_id  UUID          NOT NULL,
    area_key VARCHAR(16)   NOT NULL,
    role     VARCHAR(9)    NOT NULL,
    weight   NUMERIC(4, 3),
    CONSTRAINT pk_goal_ikigai_area PRIMARY KEY (goal_id, area_key),
    CONSTRAINT fk_goal_ikigai_area_goal FOREIGN KEY (goal_id) REFERENCES goal (id) ON DELETE CASCADE,
    CONSTRAINT ck_goal_ikigai_area_key CHECK (area_key IN
        ('CAREER', 'FINANCE', 'HEALTH', 'LOVE', 'PASSION', 'FRIENDSHIP', 'FAMILY')),
    CONSTRAINT ck_goal_ikigai_area_role CHECK (role IN ('PRIMARY', 'SECONDARY')),
    CONSTRAINT ck_goal_ikigai_area_weight CHECK (weight > 0 AND weight <= 1)
);
CREATE UNIQUE INDEX ux_goal_ikigai_area_primary ON goal_ikigai_area (goal_id) WHERE role = 'PRIMARY';
CREATE INDEX ix_goal_ikigai_area_key ON goal_ikigai_area (area_key, goal_id);
COMMENT ON TABLE goal_ikigai_area IS 'Module goals. Goal-to-Life-Dimension assignment (canonical keys, PLAN-BACKEND B-3).';
COMMENT ON COLUMN goal_ikigai_area.weight IS 'Optional contribution weight, 0 < weight <= 1 (null = 1).';
