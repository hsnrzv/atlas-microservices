-- V90 property: candidate properties the owner compares (project-instruction §6.3, BE-8.41). Every amount of a
-- candidate is in its currency and is the owner's own assumption (price, rent, vacancy), dated by estimate_date.
-- goal_id and node_id are logical references into the goals module; GoalDeleted / GoalNodesDeleted clear them.
-- Nothing here is part of finance: money that should count is a finance goal impact on the linked goal.

CREATE TABLE property_candidate (
    id                    UUID          NOT NULL,
    owner_id              UUID          NOT NULL,
    title                 VARCHAR(160)  NOT NULL,
    location_label        VARCHAR(200),
    listing_url           VARCHAR(2000),
    stage                 VARCHAR(16)   NOT NULL,
    currency              VARCHAR(3)    NOT NULL,
    purchase_price        NUMERIC(19,4),
    living_area_sqm       NUMERIC(9,2),
    expected_monthly_rent NUMERIC(19,4),
    vacancy_percent       NUMERIC(5,2),
    estimate_date         DATE,
    goal_id               UUID,
    node_id               UUID,
    notes                 VARCHAR(4000),
    created_at            TIMESTAMPTZ   NOT NULL,
    updated_at            TIMESTAMPTZ   NOT NULL,
    version               BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT pk_property_candidate PRIMARY KEY (id),
    CONSTRAINT uq_property_candidate_owner_id_id UNIQUE (owner_id, id),
    CONSTRAINT fk_property_candidate_owner FOREIGN KEY (owner_id)
        REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_property_candidate_title_not_blank CHECK (length(btrim(title)) > 0),
    CONSTRAINT ck_property_candidate_location_not_blank CHECK (length(btrim(location_label)) > 0),
    CONSTRAINT ck_property_candidate_listing_url CHECK (listing_url ~ '^https?://[^[:space:]]+$'),
    CONSTRAINT ck_property_candidate_stage CHECK (stage IN
        ('IDEA', 'RESEARCHING', 'VIEWED', 'OFFER_MADE', 'PURCHASED', 'RENTED_OUT', 'REJECTED')),
    CONSTRAINT ck_property_candidate_currency CHECK (currency ~ '^[A-Z]{3}$'),
    CONSTRAINT ck_property_candidate_purchase_price CHECK (purchase_price >= 0),
    CONSTRAINT ck_property_candidate_living_area CHECK (living_area_sqm > 0),
    CONSTRAINT ck_property_candidate_monthly_rent CHECK (expected_monthly_rent >= 0),
    CONSTRAINT ck_property_candidate_vacancy CHECK (vacancy_percent BETWEEN 0 AND 100),
    CONSTRAINT ck_property_candidate_node_needs_goal CHECK (node_id IS NULL OR goal_id IS NOT NULL)
);
CREATE INDEX ix_property_candidate_owner_updated ON property_candidate (owner_id, updated_at DESC);
CREATE INDEX ix_property_candidate_owner_goal ON property_candidate (owner_id, goal_id);
COMMENT ON TABLE property_candidate IS 'Module property. A property the owner considers, with their own assumptions; information only, never part of finance.';
COMMENT ON COLUMN property_candidate.listing_url IS 'Link entered by the owner (http or https); never fetched.';
COMMENT ON COLUMN property_candidate.currency IS 'ISO 4217 code of every amount of the candidate, its cost items and financing options.';
COMMENT ON COLUMN property_candidate.estimate_date IS 'The date of the owner''s assumptions, shown with every evaluation.';
COMMENT ON COLUMN property_candidate.goal_id IS 'Logical reference to goal.id (goals module).';
COMMENT ON COLUMN property_candidate.node_id IS 'Logical reference to goal_node.id of the candidate''s goal.';
