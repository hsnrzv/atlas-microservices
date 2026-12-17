-- V17 capacity: the owner's weekly availability (PLAN-DATABASE §6.3, BE-6.10). The root row carries the version
-- of the whole availability and is created lazily on the first write (INSERT ... ON CONFLICT DO NOTHING); a PUT
-- replaces all entries.

CREATE TABLE capacity_availability (
    owner_id   UUID        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version    BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT pk_capacity_availability PRIMARY KEY (owner_id),
    CONSTRAINT fk_capacity_availability_owner FOREIGN KEY (owner_id)
        REFERENCES profile_app_user (id) ON DELETE RESTRICT
);
COMMENT ON TABLE capacity_availability IS 'Module capacity. Availability aggregate root (one per owner, version of all entries).';

CREATE TABLE capacity_weekly_availability (
    id                UUID        NOT NULL,
    owner_id          UUID        NOT NULL,
    effective_from    DATE        NOT NULL,
    mode              VARCHAR(12) NOT NULL,
    total_minutes     INTEGER,
    monday_minutes    INTEGER,
    tuesday_minutes   INTEGER,
    wednesday_minutes INTEGER,
    thursday_minutes  INTEGER,
    friday_minutes    INTEGER,
    saturday_minutes  INTEGER,
    sunday_minutes    INTEGER,
    CONSTRAINT pk_capacity_weekly_availability PRIMARY KEY (id),
    CONSTRAINT fk_capacity_weekly_availability_root FOREIGN KEY (owner_id)
        REFERENCES capacity_availability (owner_id) ON DELETE CASCADE,
    CONSTRAINT uq_capacity_weekly_availability_owner_from UNIQUE (owner_id, effective_from),
    CONSTRAINT ck_capacity_weekly_availability_mode CHECK (mode IN ('PER_WEEKDAY', 'WEEKLY_TOTAL')),
    CONSTRAINT ck_capacity_weekly_availability_total
        CHECK ((mode = 'WEEKLY_TOTAL') = (total_minutes IS NOT NULL)),
    CONSTRAINT ck_capacity_weekly_availability_total_range CHECK (total_minutes BETWEEN 0 AND 10080),
    CONSTRAINT ck_capacity_weekly_availability_weekdays CHECK (
        (mode = 'PER_WEEKDAY' AND num_nulls(monday_minutes, tuesday_minutes, wednesday_minutes, thursday_minutes,
            friday_minutes, saturday_minutes, sunday_minutes) = 0)
        OR (mode <> 'PER_WEEKDAY' AND num_nonnulls(monday_minutes, tuesday_minutes, wednesday_minutes,
            thursday_minutes, friday_minutes, saturday_minutes, sunday_minutes) = 0)),
    CONSTRAINT ck_capacity_weekly_availability_weekday_range CHECK (
        monday_minutes BETWEEN 0 AND 1440 AND tuesday_minutes BETWEEN 0 AND 1440
        AND wednesday_minutes BETWEEN 0 AND 1440 AND thursday_minutes BETWEEN 0 AND 1440
        AND friday_minutes BETWEEN 0 AND 1440 AND saturday_minutes BETWEEN 0 AND 1440
        AND sunday_minutes BETWEEN 0 AND 1440)
);
COMMENT ON TABLE capacity_weekly_availability IS 'Module capacity. Available minutes per week from effective_from on: a weekly total or per weekday.';
COMMENT ON COLUMN capacity_weekly_availability.total_minutes IS 'Minutes per week (WEEKLY_TOTAL only).';
