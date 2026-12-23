-- V22 career: learning items (project-instruction §6.2, BE-8.03): books, courses, articles, videos, certifications
-- and practice projects, with an optional user-supplied link, status, target date, estimated cost and the skills they
-- build. goal_id and node_id are logical references into the goals module; GoalDeleted / GoalNodesDeleted clear them.
-- Links and costs are what the owner entered; nothing is looked up or suggested. The estimated cost is information
-- only: projections count only finance goal impacts.

CREATE TABLE career_learning_item (
    id                    UUID          NOT NULL,
    owner_id              UUID          NOT NULL,
    kind                  VARCHAR(20)   NOT NULL,
    title                 VARCHAR(200)  NOT NULL,
    provider              VARCHAR(200),
    url                   VARCHAR(2000),
    status                VARCHAR(12)   NOT NULL,
    goal_id               UUID,
    node_id               UUID,
    target_date           DATE,
    target_date_precision VARCHAR(12),
    completed_on          DATE,
    cost_amount           NUMERIC(19,4),
    cost_currency         VARCHAR(3),
    prerequisites         TEXT,
    notes                 TEXT,
    created_at            TIMESTAMPTZ   NOT NULL,
    updated_at            TIMESTAMPTZ   NOT NULL,
    version               BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT pk_career_learning_item PRIMARY KEY (id),
    CONSTRAINT uq_career_learning_item_owner_id_id UNIQUE (owner_id, id),
    CONSTRAINT fk_career_learning_item_owner FOREIGN KEY (owner_id)
        REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_career_learning_item_kind CHECK (kind IN
        ('BOOK', 'COURSE', 'ARTICLE', 'VIDEO', 'CERTIFICATION', 'PRACTICE_PROJECT', 'OTHER')),
    CONSTRAINT ck_career_learning_item_title_not_blank CHECK (length(btrim(title)) > 0),
    CONSTRAINT ck_career_learning_item_url CHECK (url ~ '^https?://[^[:space:]]+$'),
    CONSTRAINT ck_career_learning_item_status CHECK (status IN ('PLANNED', 'IN_PROGRESS', 'COMPLETED', 'DROPPED')),
    CONSTRAINT ck_career_learning_item_completed CHECK ((status = 'COMPLETED') = (completed_on IS NOT NULL)),
    CONSTRAINT ck_career_learning_item_node_needs_goal CHECK (node_id IS NULL OR goal_id IS NOT NULL),
    CONSTRAINT ck_career_learning_item_target_precision
        CHECK ((target_date IS NULL) = (target_date_precision IS NULL)),
    CONSTRAINT ck_career_learning_item_target_normalised CHECK (
        target_date_precision IS NULL
        OR target_date_precision IN ('DAY', 'APPROXIMATE')
        OR (target_date_precision = 'MONTH' AND extract(DAY FROM target_date) = 1)
        OR (target_date_precision = 'QUARTER' AND extract(DAY FROM target_date) = 1
            AND extract(MONTH FROM target_date) IN (1, 4, 7, 10))
        OR (target_date_precision = 'YEAR' AND extract(DAY FROM target_date) = 1
            AND extract(MONTH FROM target_date) = 1)),
    CONSTRAINT ck_career_learning_item_cost CHECK ((cost_amount IS NULL) = (cost_currency IS NULL)
        AND (cost_amount IS NULL OR cost_amount >= 0)),
    CONSTRAINT ck_career_learning_item_cost_currency CHECK (cost_currency ~ '^[A-Z]{3}$'),
    CONSTRAINT ck_career_learning_item_prerequisites_length CHECK (length(prerequisites) <= 2000),
    CONSTRAINT ck_career_learning_item_notes_length CHECK (length(notes) <= 2000)
);
CREATE INDEX ix_career_learning_item_owner_goal ON career_learning_item (owner_id, goal_id);
COMMENT ON TABLE career_learning_item IS 'Module career. A book, course, certification, practice project or other learning item the owner plans or follows.';
COMMENT ON COLUMN career_learning_item.url IS 'Link entered by the owner (http or https); never generated.';
COMMENT ON COLUMN career_learning_item.cost_amount IS 'Estimated cost as entered; information only, not part of finance projections.';
COMMENT ON COLUMN career_learning_item.goal_id IS 'Logical reference to goal.id (goals module).';
COMMENT ON COLUMN career_learning_item.node_id IS 'Logical reference to goal_node.id of the item''s goal.';

CREATE TABLE career_learning_item_skill (
    item_id  UUID NOT NULL,
    skill_id UUID NOT NULL,
    owner_id UUID NOT NULL,
    CONSTRAINT pk_career_learning_item_skill PRIMARY KEY (item_id, skill_id),
    -- Both composite keys carry the owner, so an item can only reference the owner's own skills.
    CONSTRAINT fk_career_learning_item_skill_item FOREIGN KEY (owner_id, item_id)
        REFERENCES career_learning_item (owner_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_career_learning_item_skill_skill FOREIGN KEY (owner_id, skill_id)
        REFERENCES career_skill (owner_id, id) ON DELETE CASCADE
);
CREATE INDEX ix_career_learning_item_skill_skill ON career_learning_item_skill (skill_id);
COMMENT ON TABLE career_learning_item_skill IS 'Module career. The skills a learning item builds; removed with the item or the skill.';
