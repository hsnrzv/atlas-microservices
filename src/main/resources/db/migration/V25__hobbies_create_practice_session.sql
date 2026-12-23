-- V25 hobbies: the log of practice sessions (BE-8.13): actual time spent on a hobby on a day (1-1440 minutes).
-- Planned time is a capacity time plan on the hobby's goal; this log never feeds capacity. Removed with the hobby;
-- the composite FK keeps the session's owner equal to the hobby's owner.

CREATE TABLE hobby_practice_session (
    id               UUID          NOT NULL,
    owner_id         UUID          NOT NULL,
    hobby_id         UUID          NOT NULL,
    occurred_on      DATE          NOT NULL,
    duration_minutes INTEGER       NOT NULL,
    note             VARCHAR(1000),
    created_at       TIMESTAMPTZ   NOT NULL,
    updated_at       TIMESTAMPTZ   NOT NULL,
    version          BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT pk_hobby_practice_session PRIMARY KEY (id),
    CONSTRAINT fk_hobby_practice_session_hobby FOREIGN KEY (owner_id, hobby_id)
        REFERENCES hobby (owner_id, id) ON DELETE CASCADE,
    CONSTRAINT ck_hobby_practice_session_duration CHECK (duration_minutes BETWEEN 1 AND 1440)
);
CREATE INDEX ix_hobby_practice_session_owner_hobby ON hobby_practice_session (owner_id, hobby_id);
CREATE INDEX ix_hobby_practice_session_hobby_occurred ON hobby_practice_session (hobby_id, occurred_on DESC);
CREATE INDEX ix_hobby_practice_session_owner_occurred ON hobby_practice_session (owner_id, occurred_on);
COMMENT ON TABLE hobby_practice_session IS 'Module hobbies. A logged practice session (actual time) of a hobby.';
