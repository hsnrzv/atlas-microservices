-- V14 finance: planned financial impacts of goals (project-instruction §7.2), their CUSTOM payment schedules, the
-- finance Idempotency-Key store, and the link from a realised impact to the actual baseline item. PLAN-DATABASE §6.3.

CREATE TABLE finance_goal_impact (
    id                       UUID           NOT NULL,
    owner_id                 UUID           NOT NULL,
    goal_id                  UUID           NOT NULL,
    node_id                  UUID,
    title                    VARCHAR(200)   NOT NULL,
    category                 VARCHAR(13)    NOT NULL,
    amount                   NUMERIC(19, 4) NOT NULL,
    currency                 VARCHAR(3)     NOT NULL,
    amount_low               NUMERIC(19, 4),
    amount_high              NUMERIC(19, 4),
    frequency                VARCHAR(9)     NOT NULL,
    effective_from           DATE           NOT NULL,
    effective_from_precision VARCHAR(12)    NOT NULL,
    effective_to             DATE,
    effective_to_precision   VARCHAR(12),
    state                    VARCHAR(9)     NOT NULL,
    realized_at              TIMESTAMPTZ,
    notes                    VARCHAR(2000),
    account_category         VARCHAR(40),
    created_at               TIMESTAMPTZ    NOT NULL,
    updated_at               TIMESTAMPTZ    NOT NULL,
    version                  BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT pk_finance_goal_impact PRIMARY KEY (id),
    CONSTRAINT uq_finance_goal_impact_owner_id_id UNIQUE (owner_id, id),
    CONSTRAINT uq_finance_goal_impact_id_currency UNIQUE (id, currency),
    CONSTRAINT fk_finance_goal_impact_owner FOREIGN KEY (owner_id) REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_finance_goal_impact_title_not_blank CHECK (length(btrim(title)) > 0),
    CONSTRAINT ck_finance_goal_impact_category CHECK (category IN
        ('INCOME', 'EXPENSE', 'SAVINGS', 'ASSET', 'LIABILITY', 'DEBT_SERVICE', 'ONE_TIME_COST')),
    CONSTRAINT ck_finance_goal_impact_amount CHECK (amount >= 0),
    CONSTRAINT ck_finance_goal_impact_currency CHECK (currency ~ '^[A-Z]{3}$'),
    -- Optional confidence range in the impact's currency: low <= amount <= high.
    CONSTRAINT ck_finance_goal_impact_confidence CHECK (
        (amount_low IS NULL AND amount_high IS NULL)
        OR (amount_low IS NOT NULL AND amount_high IS NOT NULL
            AND amount_low >= 0 AND amount_low <= amount AND amount <= amount_high)),
    CONSTRAINT ck_finance_goal_impact_frequency
        CHECK (frequency IN ('ONE_TIME', 'WEEKLY', 'MONTHLY', 'QUARTERLY', 'YEARLY', 'CUSTOM')),
    CONSTRAINT ck_finance_goal_impact_from_normalised CHECK (
        effective_from_precision IN ('DAY', 'APPROXIMATE')
        OR (effective_from_precision = 'MONTH' AND extract(DAY FROM effective_from) = 1)
        OR (effective_from_precision = 'QUARTER' AND extract(DAY FROM effective_from) = 1
            AND extract(MONTH FROM effective_from) IN (1, 4, 7, 10))
        OR (effective_from_precision = 'YEAR' AND extract(DAY FROM effective_from) = 1
            AND extract(MONTH FROM effective_from) = 1)),
    CONSTRAINT ck_finance_goal_impact_to_precision CHECK ((effective_to IS NULL) = (effective_to_precision IS NULL)),
    CONSTRAINT ck_finance_goal_impact_to_normalised CHECK (
        effective_to_precision IS NULL
        OR effective_to_precision IN ('DAY', 'APPROXIMATE')
        OR (effective_to_precision = 'MONTH' AND extract(DAY FROM effective_to) = 1)
        OR (effective_to_precision = 'QUARTER' AND extract(DAY FROM effective_to) = 1
            AND extract(MONTH FROM effective_to) IN (1, 4, 7, 10))
        OR (effective_to_precision = 'YEAR' AND extract(DAY FROM effective_to) = 1
            AND extract(MONTH FROM effective_to) = 1)),
    CONSTRAINT ck_finance_goal_impact_period CHECK (effective_to IS NULL OR effective_to >= effective_from),
    CONSTRAINT ck_finance_goal_impact_state CHECK (state IN ('PLANNED', 'SCENARIO', 'COMMITTED', 'REALIZED')),
    CONSTRAINT ck_finance_goal_impact_realized CHECK ((state = 'REALIZED') = (realized_at IS NOT NULL))
);
CREATE INDEX ix_finance_goal_impact_owner_goal ON finance_goal_impact (owner_id, goal_id);
COMMENT ON TABLE finance_goal_impact IS 'Module finance. Planned money effects of a goal; never part of the actual baseline until realised.';
COMMENT ON COLUMN finance_goal_impact.goal_id IS 'Logical reference to goal.id (module boundary); removed on GoalDeleted.';
COMMENT ON COLUMN finance_goal_impact.node_id IS 'Logical reference to goal_node.id; cleared on GoalNodesDeleted.';

CREATE TABLE finance_goal_impact_schedule_item (
    impact_id UUID           NOT NULL,
    due_date  DATE           NOT NULL,
    amount    NUMERIC(19, 4) NOT NULL,
    currency  VARCHAR(3)     NOT NULL,
    CONSTRAINT pk_finance_goal_impact_schedule_item PRIMARY KEY (impact_id, due_date),
    -- The composite key forces the impact's currency; ON UPDATE follows a currency change of the impact.
    CONSTRAINT fk_finance_goal_impact_schedule_item_impact FOREIGN KEY (impact_id, currency)
        REFERENCES finance_goal_impact (id, currency) ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT ck_finance_goal_impact_schedule_item_amount CHECK (amount > 0)
);
COMMENT ON TABLE finance_goal_impact_schedule_item IS 'Module finance. Due amounts of a CUSTOM impact (e.g. tuition instalments).';

-- A realised impact points at its actual baseline item; deleting the impact keeps the (actual) item.
ALTER TABLE finance_income_source ADD CONSTRAINT fk_finance_income_source_origin_impact
    FOREIGN KEY (owner_id, origin_impact_id) REFERENCES finance_goal_impact (owner_id, id)
    ON DELETE SET NULL (origin_impact_id);
ALTER TABLE finance_expense ADD CONSTRAINT fk_finance_expense_origin_impact
    FOREIGN KEY (owner_id, origin_impact_id) REFERENCES finance_goal_impact (owner_id, id)
    ON DELETE SET NULL (origin_impact_id);
ALTER TABLE finance_saving_position ADD CONSTRAINT fk_finance_saving_position_origin_impact
    FOREIGN KEY (owner_id, origin_impact_id) REFERENCES finance_goal_impact (owner_id, id)
    ON DELETE SET NULL (origin_impact_id);

CREATE TABLE finance_idempotency_key (
    owner_id        UUID         NOT NULL,
    endpoint        VARCHAR(100) NOT NULL,
    idempotency_key UUID         NOT NULL,
    request_hash    VARCHAR(64)  NOT NULL,
    state           VARCHAR(11)  NOT NULL,
    response_status SMALLINT,
    response_body   JSONB,
    resource_id     UUID,
    created_at      TIMESTAMPTZ  NOT NULL,
    expires_at      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_finance_idempotency_key PRIMARY KEY (owner_id, endpoint, idempotency_key),
    CONSTRAINT fk_finance_idempotency_key_owner FOREIGN KEY (owner_id)
        REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_finance_idempotency_key_state CHECK (state IN ('IN_PROGRESS', 'COMPLETED')),
    CONSTRAINT ck_finance_idempotency_key_completed
        CHECK ((state = 'COMPLETED') = (response_status IS NOT NULL)),
    CONSTRAINT ck_finance_idempotency_key_hash CHECK (request_hash ~ '^[0-9a-f]{64}$')
);
CREATE INDEX ix_finance_idempotency_key_expires ON finance_idempotency_key (expires_at);
COMMENT ON TABLE finance_idempotency_key IS 'Module finance. Idempotency keys (24 h lifetime) with the stored response.';
