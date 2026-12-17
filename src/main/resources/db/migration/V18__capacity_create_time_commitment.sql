-- V18 capacity: fixed time commitments that reduce the free time of a week (PLAN-DATABASE §6.3, BE-6.11).
-- WEEKLY commitments recur from effective_from (to effective_to, if set), optionally on one weekday; a ONE_TIME
-- commitment takes place on effective_from.

CREATE TABLE capacity_time_commitment (
    id             UUID         NOT NULL,
    owner_id       UUID         NOT NULL,
    title          VARCHAR(200) NOT NULL,
    recurrence     VARCHAR(8)   NOT NULL,
    day_of_week    VARCHAR(9),
    minutes        INTEGER      NOT NULL,
    effective_from DATE         NOT NULL,
    effective_to   DATE,
    notes          TEXT,
    created_at     TIMESTAMPTZ  NOT NULL,
    updated_at     TIMESTAMPTZ  NOT NULL,
    version        BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_capacity_time_commitment PRIMARY KEY (id),
    CONSTRAINT fk_capacity_time_commitment_owner FOREIGN KEY (owner_id)
        REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_capacity_time_commitment_title_not_blank CHECK (length(btrim(title)) > 0),
    CONSTRAINT ck_capacity_time_commitment_recurrence CHECK (recurrence IN ('WEEKLY', 'ONE_TIME')),
    CONSTRAINT ck_capacity_time_commitment_day_of_week CHECK (day_of_week IN
        ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')),
    CONSTRAINT ck_capacity_time_commitment_one_time
        CHECK (recurrence = 'WEEKLY' OR (day_of_week IS NULL AND effective_to IS NULL)),
    CONSTRAINT ck_capacity_time_commitment_minutes CHECK (minutes >= 1 AND minutes <=
        CASE WHEN day_of_week IS NOT NULL OR recurrence = 'ONE_TIME' THEN 1440 ELSE 10080 END),
    CONSTRAINT ck_capacity_time_commitment_period CHECK (effective_to >= effective_from),
    CONSTRAINT ck_capacity_time_commitment_notes_length CHECK (length(notes) <= 2000)
);
CREATE INDEX ix_capacity_time_commitment_owner_from ON capacity_time_commitment (owner_id, effective_from);
COMMENT ON TABLE capacity_time_commitment IS 'Module capacity. Fixed weekly or one-time commitments (work, appointments) that use up available time.';
COMMENT ON COLUMN capacity_time_commitment.minutes IS 'Minutes per week (WEEKLY without day_of_week), per day (WEEKLY with day_of_week) or on the date (ONE_TIME).';
COMMENT ON COLUMN capacity_time_commitment.effective_from IS 'First day of a WEEKLY commitment; the date of a ONE_TIME commitment.';
