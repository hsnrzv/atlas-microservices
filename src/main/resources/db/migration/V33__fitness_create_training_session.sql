-- V33 fitness: training sessions the owner logs (BE-8.24): date (not in the future, checked by the service), kind,
-- title, duration and the perceived effort. Counted per ISO week against the profile's cadence target by
-- GET /fitness/week. Sensitive (§13).

CREATE TABLE fitness_training_session (
    id               UUID           NOT NULL,
    owner_id         UUID           NOT NULL,
    occurred_on      DATE           NOT NULL,
    kind             VARCHAR(16)    NOT NULL,
    title            VARCHAR(120)   NOT NULL,
    duration_minutes INTEGER        NOT NULL,
    perceived_effort SMALLINT,
    note             VARCHAR(1000),
    created_at       TIMESTAMPTZ    NOT NULL,
    updated_at       TIMESTAMPTZ    NOT NULL,
    version          BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT pk_fitness_training_session PRIMARY KEY (id),
    CONSTRAINT fk_fitness_training_session_owner FOREIGN KEY (owner_id)
        REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_fitness_training_session_kind CHECK (kind IN ('STRENGTH', 'CARDIO', 'MOBILITY', 'SPORT', 'OTHER')),
    CONSTRAINT ck_fitness_training_session_title_not_blank CHECK (length(btrim(title)) > 0),
    CONSTRAINT ck_fitness_training_session_duration CHECK (duration_minutes BETWEEN 1 AND 1440),
    CONSTRAINT ck_fitness_training_session_effort CHECK (perceived_effort BETWEEN 1 AND 10)
);
CREATE INDEX ix_fitness_training_session_owner_occurred ON fitness_training_session (owner_id, occurred_on DESC);
COMMENT ON TABLE fitness_training_session IS 'Module fitness. A training session the owner logged. Sensitive.';
