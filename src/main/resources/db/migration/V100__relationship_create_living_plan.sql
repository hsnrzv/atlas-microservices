-- V100 relationship: living plans (project-instruction §6.4, BE-8.51): a planned change of the owner's living
-- arrangement (current -> target arrangement, target date, status) and the goal whose nodes carry the steps. Private
-- and optional: only the owner's own free text, no other person is modelled. goal_id and node_id are logical
-- references into the goals module; GoalDeleted / GoalNodesDeleted clear them in the deleting transaction. Money is
-- never stored here: moving costs, deposit and rent are finance goal impacts on the linked goal.

CREATE TABLE relationship_living_plan (
    id                    UUID          NOT NULL,
    owner_id              UUID          NOT NULL,
    title                 VARCHAR(160)  NOT NULL,
    current_arrangement   VARCHAR(16)   NOT NULL,
    target_arrangement    VARCHAR(16)   NOT NULL,
    target_date           DATE,
    target_date_precision VARCHAR(8),
    status                VARCHAR(16)   NOT NULL,
    goal_id               UUID,
    node_id               UUID,
    notes                 VARCHAR(4000),
    created_at            TIMESTAMPTZ   NOT NULL,
    updated_at            TIMESTAMPTZ   NOT NULL,
    version               BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT pk_relationship_living_plan PRIMARY KEY (id),
    CONSTRAINT uq_relationship_living_plan_owner_id_id UNIQUE (owner_id, id),
    CONSTRAINT fk_relationship_living_plan_owner FOREIGN KEY (owner_id)
        REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_relationship_living_plan_title_not_blank CHECK (length(btrim(title)) > 0),
    CONSTRAINT ck_relationship_living_plan_current_arrangement CHECK (current_arrangement IN
        ('LIVING_ALONE', 'WITH_PARTNER', 'WITH_FAMILY', 'SHARED_FLAT', 'OTHER')),
    CONSTRAINT ck_relationship_living_plan_target_arrangement CHECK (target_arrangement IN
        ('LIVING_ALONE', 'WITH_PARTNER', 'WITH_FAMILY', 'SHARED_FLAT', 'OTHER')),
    CONSTRAINT ck_relationship_living_plan_arrangement_change CHECK (current_arrangement <> target_arrangement
        OR current_arrangement = 'OTHER'),
    CONSTRAINT ck_relationship_living_plan_status CHECK (status IN
        ('EXPLORING', 'PLANNED', 'IN_PROGRESS', 'DONE', 'DROPPED')),
    CONSTRAINT ck_relationship_living_plan_target_precision
        CHECK ((target_date IS NULL) = (target_date_precision IS NULL)),
    CONSTRAINT ck_relationship_living_plan_target_normalised CHECK (
        target_date_precision IS NULL
        OR target_date_precision = 'DAY'
        OR (target_date_precision = 'MONTH' AND extract(DAY FROM target_date) = 1)
        OR (target_date_precision = 'QUARTER' AND extract(DAY FROM target_date) = 1
            AND extract(MONTH FROM target_date) IN (1, 4, 7, 10))
        OR (target_date_precision = 'YEAR' AND extract(DAY FROM target_date) = 1
            AND extract(MONTH FROM target_date) = 1)),
    CONSTRAINT ck_relationship_living_plan_node_needs_goal CHECK (node_id IS NULL OR goal_id IS NOT NULL)
);
CREATE INDEX ix_relationship_living_plan_owner_goal ON relationship_living_plan (owner_id, goal_id);
COMMENT ON TABLE relationship_living_plan IS 'Module relationship. A planned change of the owner''s living arrangement; sensitive, never logged or exported.';
COMMENT ON COLUMN relationship_living_plan.goal_id IS 'Logical reference to goal.id (goals module); its finance impacts carry the money.';
COMMENT ON COLUMN relationship_living_plan.node_id IS 'Logical reference to goal_node.id of the plan''s goal.';
