-- V20 career: the owner's professional-development baseline (project-instruction §6.2, BE-8.01): the current role,
-- the desired target role and optionally the goal that plans the transition. One row per owner, created on the
-- first write. goal_id is a logical reference into the goals module (no cross-module FK); the goals module's
-- GoalDeleted event clears it in the deleting transaction.

CREATE TABLE career_profile (
    owner_id           UUID         NOT NULL,
    current_role_title VARCHAR(200),
    target_role_title  VARCHAR(200),
    goal_id            UUID,
    notes              TEXT,
    created_at         TIMESTAMPTZ  NOT NULL,
    updated_at         TIMESTAMPTZ  NOT NULL,
    version            BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_career_profile PRIMARY KEY (owner_id),
    CONSTRAINT fk_career_profile_owner FOREIGN KEY (owner_id) REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_career_profile_current_role_not_blank CHECK (length(btrim(current_role_title)) > 0),
    CONSTRAINT ck_career_profile_target_role_not_blank CHECK (length(btrim(target_role_title)) > 0),
    CONSTRAINT ck_career_profile_notes_length CHECK (length(notes) <= 2000)
);
CREATE INDEX ix_career_profile_goal ON career_profile (goal_id);
COMMENT ON TABLE career_profile IS 'Module career. The owner''s current and target role and the goal that plans the transition.';
COMMENT ON COLUMN career_profile.goal_id IS 'Logical reference to goal.id (goals module); NULL if no transition goal is linked.';
