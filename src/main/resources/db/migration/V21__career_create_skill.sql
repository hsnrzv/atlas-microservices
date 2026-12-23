-- V21 career: skills with a self-assessed target level and their dated self-assessments (project-instruction §6.2,
-- BE-8.02). The current level is the latest assessment; it is derived, never stored. goal_id and node_id are
-- logical references into the goals module; GoalDeleted / GoalNodesDeleted clear them in the deleting transaction.
-- Levels are the owner's own judgement on a 1 (beginner) to 5 (expert) scale.

CREATE TABLE career_skill (
    id           UUID         NOT NULL,
    owner_id     UUID         NOT NULL,
    name         VARCHAR(100) NOT NULL,
    category     VARCHAR(100),
    target_level SMALLINT,
    goal_id      UUID,
    node_id      UUID,
    notes        TEXT,
    created_at   TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL,
    version      BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_career_skill PRIMARY KEY (id),
    CONSTRAINT uq_career_skill_owner_id_id UNIQUE (owner_id, id),
    CONSTRAINT fk_career_skill_owner FOREIGN KEY (owner_id) REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_career_skill_name_not_blank CHECK (length(btrim(name)) > 0),
    CONSTRAINT ck_career_skill_category_not_blank CHECK (length(btrim(category)) > 0),
    CONSTRAINT ck_career_skill_target_level CHECK (target_level BETWEEN 1 AND 5),
    CONSTRAINT ck_career_skill_node_needs_goal CHECK (node_id IS NULL OR goal_id IS NOT NULL),
    CONSTRAINT ck_career_skill_notes_length CHECK (length(notes) <= 2000)
);
CREATE UNIQUE INDEX ux_career_skill_owner_name ON career_skill (owner_id, lower(name));
CREATE INDEX ix_career_skill_owner_goal ON career_skill (owner_id, goal_id);
COMMENT ON TABLE career_skill IS 'Module career. A skill or competency the owner tracks, with a self-assessed target level (1-5).';
COMMENT ON COLUMN career_skill.goal_id IS 'Logical reference to goal.id (goals module).';
COMMENT ON COLUMN career_skill.node_id IS 'Logical reference to goal_node.id of the skill''s goal.';

CREATE TABLE career_skill_assessment (
    id          UUID        NOT NULL,
    skill_id    UUID        NOT NULL,
    level       SMALLINT    NOT NULL,
    assessed_on DATE        NOT NULL,
    notes       TEXT,
    created_at  TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_career_skill_assessment PRIMARY KEY (id),
    CONSTRAINT fk_career_skill_assessment_skill FOREIGN KEY (skill_id) REFERENCES career_skill (id) ON DELETE CASCADE,
    CONSTRAINT ck_career_skill_assessment_level CHECK (level BETWEEN 1 AND 5),
    CONSTRAINT ck_career_skill_assessment_notes_length CHECK (length(notes) <= 2000)
);
CREATE INDEX ix_career_skill_assessment_skill ON career_skill_assessment (skill_id, assessed_on);
COMMENT ON TABLE career_skill_assessment IS 'Module career. A dated self-assessment of a skill (1-5); the latest one is the current level.';
