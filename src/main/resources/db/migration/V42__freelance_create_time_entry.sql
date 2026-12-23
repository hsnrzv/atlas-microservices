-- V42 freelance: time logged on a side-business project (project-instruction §6.6, BE-8.33). An entry belongs to one
-- project of the same owner (composite FK) and goes with it; it is only a duration on a day, never money.

CREATE TABLE freelance_time_entry (
    id               UUID          NOT NULL,
    owner_id         UUID          NOT NULL,
    project_id       UUID          NOT NULL,
    occurred_on      DATE          NOT NULL,
    duration_minutes INTEGER       NOT NULL,
    note             VARCHAR(1000),
    created_at       TIMESTAMPTZ   NOT NULL,
    updated_at       TIMESTAMPTZ   NOT NULL,
    version          BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT pk_freelance_time_entry PRIMARY KEY (id),
    CONSTRAINT fk_freelance_time_entry_owner FOREIGN KEY (owner_id) REFERENCES profile_app_user (id)
        ON DELETE RESTRICT,
    CONSTRAINT fk_freelance_time_entry_project FOREIGN KEY (owner_id, project_id)
        REFERENCES freelance_project (owner_id, id) ON DELETE CASCADE,
    CONSTRAINT ck_freelance_time_entry_duration CHECK (duration_minutes BETWEEN 1 AND 1440)
);
CREATE INDEX ix_freelance_time_entry_project_occurred ON freelance_time_entry (project_id, occurred_on DESC);
COMMENT ON TABLE freelance_time_entry IS 'Module freelance. Minutes worked on a project on one day.';
