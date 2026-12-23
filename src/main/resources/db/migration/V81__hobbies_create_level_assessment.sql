-- V81 hobbies: dated self-assessments of a hobby's level (BE-8.12), 1 (beginner) to 5 (expert), like career skills.
-- The current level is the latest assessment (by assessed_on, then created_at); it is derived, never stored.
-- Create/delete only (no version); removed with the hobby. The composite FK keeps the assessment's owner equal to
-- the hobby's owner.

CREATE TABLE hobby_level_assessment (
    id          UUID          NOT NULL,
    owner_id    UUID          NOT NULL,
    hobby_id    UUID          NOT NULL,
    assessed_on DATE          NOT NULL,
    level       SMALLINT      NOT NULL,
    note        VARCHAR(1000),
    created_at  TIMESTAMPTZ   NOT NULL,
    updated_at  TIMESTAMPTZ   NOT NULL,
    CONSTRAINT pk_hobby_level_assessment PRIMARY KEY (id),
    CONSTRAINT fk_hobby_level_assessment_hobby FOREIGN KEY (owner_id, hobby_id)
        REFERENCES hobby (owner_id, id) ON DELETE CASCADE,
    CONSTRAINT ck_hobby_level_assessment_level CHECK (level BETWEEN 1 AND 5)
);
CREATE INDEX ix_hobby_level_assessment_owner_hobby ON hobby_level_assessment (owner_id, hobby_id);
CREATE INDEX ix_hobby_level_assessment_hobby ON hobby_level_assessment (hobby_id, assessed_on);
COMMENT ON TABLE hobby_level_assessment IS 'Module hobbies. A dated self-assessment of a hobby (1-5); the latest one is the current level.';
