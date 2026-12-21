-- V13 finance: the owner's actual financial baseline (project-instruction §6.1): income sources, recurring
-- expenses and saving positions, versioned together through the root row. PLAN-DATABASE §6.3.
-- origin_impact_id (the realised goal impact, BE-6.03) gets its foreign key with finance_goal_impact in V14.

CREATE TABLE finance_baseline (
    owner_id   UUID        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version    BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT pk_finance_baseline PRIMARY KEY (owner_id),
    CONSTRAINT fk_finance_baseline_owner FOREIGN KEY (owner_id) REFERENCES profile_app_user (id) ON DELETE RESTRICT
);
COMMENT ON TABLE finance_baseline IS 'Module finance. Root of the owner''s actual baseline; its version is the baseline ETag.';

CREATE TABLE finance_income_source (
    id               UUID           NOT NULL,
    owner_id         UUID           NOT NULL,
    sort_order       SMALLINT       NOT NULL,
    name             VARCHAR(200)   NOT NULL,
    kind             VARCHAR(10)    NOT NULL,
    amount           NUMERIC(19, 4) NOT NULL,
    currency         VARCHAR(3)     NOT NULL,
    frequency        VARCHAR(9)     NOT NULL,
    basis            VARCHAR(7)     NOT NULL,
    effective_from   DATE           NOT NULL,
    effective_to     DATE,
    notes            VARCHAR(2000),
    origin_impact_id UUID,
    CONSTRAINT pk_finance_income_source PRIMARY KEY (id),
    CONSTRAINT fk_finance_income_source_baseline FOREIGN KEY (owner_id)
        REFERENCES finance_baseline (owner_id) ON DELETE CASCADE,
    CONSTRAINT uq_finance_income_source_origin_impact UNIQUE (origin_impact_id),
    CONSTRAINT ck_finance_income_source_name_not_blank CHECK (length(btrim(name)) > 0),
    CONSTRAINT ck_finance_income_source_kind CHECK (kind IN ('EMPLOYMENT', 'FREELANCE', 'RENTAL', 'OTHER')),
    CONSTRAINT ck_finance_income_source_amount CHECK (amount >= 0),
    CONSTRAINT ck_finance_income_source_currency CHECK (currency ~ '^[A-Z]{3}$'),
    CONSTRAINT ck_finance_income_source_frequency
        CHECK (frequency IN ('ONE_TIME', 'WEEKLY', 'MONTHLY', 'QUARTERLY', 'YEARLY')),
    CONSTRAINT ck_finance_income_source_basis CHECK (basis IN ('GROSS', 'NET', 'UNKNOWN')),
    CONSTRAINT ck_finance_income_source_period CHECK (effective_to IS NULL OR effective_to >= effective_from)
);
CREATE INDEX ix_finance_income_source_owner ON finance_income_source (owner_id, sort_order);
COMMENT ON TABLE finance_income_source IS 'Module finance. Actual income; basis is never assumed (§12.4).';

CREATE TABLE finance_expense (
    id               UUID           NOT NULL,
    owner_id         UUID           NOT NULL,
    sort_order       SMALLINT       NOT NULL,
    category         VARCHAR(40)    NOT NULL,
    name             VARCHAR(200),
    amount           NUMERIC(19, 4) NOT NULL,
    currency         VARCHAR(3)     NOT NULL,
    frequency        VARCHAR(9)     NOT NULL,
    effective_from   DATE           NOT NULL,
    effective_to     DATE,
    notes            VARCHAR(2000),
    origin_impact_id UUID,
    CONSTRAINT pk_finance_expense PRIMARY KEY (id),
    CONSTRAINT fk_finance_expense_baseline FOREIGN KEY (owner_id)
        REFERENCES finance_baseline (owner_id) ON DELETE CASCADE,
    CONSTRAINT uq_finance_expense_origin_impact UNIQUE (origin_impact_id),
    CONSTRAINT ck_finance_expense_category CHECK (category IN ('RENT', 'GROCERIES', 'HOUSEHOLD', 'INTERNET',
        'ELECTRICITY', 'INSURANCE', 'GYM', 'CLOTHES', 'HOBBIES', 'STREAMING', 'ONLINE_COURSES', 'EDUCATION',
        'PUBLIC_TRANSPORT', 'DEBT_SERVICE', 'OTHER')),
    CONSTRAINT ck_finance_expense_name_not_blank CHECK (length(btrim(name)) > 0),
    CONSTRAINT ck_finance_expense_amount CHECK (amount >= 0),
    CONSTRAINT ck_finance_expense_currency CHECK (currency ~ '^[A-Z]{3}$'),
    CONSTRAINT ck_finance_expense_frequency
        CHECK (frequency IN ('ONE_TIME', 'WEEKLY', 'MONTHLY', 'QUARTERLY', 'YEARLY')),
    CONSTRAINT ck_finance_expense_period CHECK (effective_to IS NULL OR effective_to >= effective_from)
);
CREATE INDEX ix_finance_expense_owner ON finance_expense (owner_id, sort_order);
COMMENT ON TABLE finance_expense IS 'Module finance. Actual recurring expenses; several rows per category are allowed.';

CREATE TABLE finance_saving_position (
    id               UUID           NOT NULL,
    owner_id         UUID           NOT NULL,
    sort_order       SMALLINT       NOT NULL,
    category         VARCHAR(20)    NOT NULL,
    name             VARCHAR(200),
    kind             VARCHAR(12)    NOT NULL,
    amount           NUMERIC(19, 4) NOT NULL,
    currency         VARCHAR(3)     NOT NULL,
    frequency        VARCHAR(9),
    valuation_date   DATE,
    effective_from   DATE,
    effective_to     DATE,
    notes            VARCHAR(2000),
    origin_impact_id UUID,
    CONSTRAINT pk_finance_saving_position PRIMARY KEY (id),
    CONSTRAINT fk_finance_saving_position_baseline FOREIGN KEY (owner_id)
        REFERENCES finance_baseline (owner_id) ON DELETE CASCADE,
    CONSTRAINT uq_finance_saving_position_origin_impact UNIQUE (origin_impact_id),
    CONSTRAINT ck_finance_saving_position_category
        CHECK (category IN ('EMERGENCY_RESERVE', 'ETF', 'STOCK', 'CASH', 'OTHER')),
    CONSTRAINT ck_finance_saving_position_name_not_blank CHECK (length(btrim(name)) > 0),
    CONSTRAINT ck_finance_saving_position_kind CHECK (kind IN ('BALANCE', 'CONTRIBUTION')),
    CONSTRAINT ck_finance_saving_position_amount CHECK (amount >= 0),
    CONSTRAINT ck_finance_saving_position_currency CHECK (currency ~ '^[A-Z]{3}$'),
    CONSTRAINT ck_finance_saving_position_frequency
        CHECK (frequency IN ('ONE_TIME', 'WEEKLY', 'MONTHLY', 'QUARTERLY', 'YEARLY')),
    -- A balance is valued on a date; a contribution recurs with a frequency over a period.
    CONSTRAINT ck_finance_saving_position_shape CHECK (
        (kind = 'BALANCE' AND valuation_date IS NOT NULL AND frequency IS NULL AND effective_from IS NULL
            AND effective_to IS NULL)
        OR (kind = 'CONTRIBUTION' AND valuation_date IS NULL AND frequency IS NOT NULL
            AND effective_from IS NOT NULL)),
    CONSTRAINT ck_finance_saving_position_period CHECK (effective_to IS NULL OR effective_to >= effective_from)
);
CREATE INDEX ix_finance_saving_position_owner ON finance_saving_position (owner_id, sort_order);
COMMENT ON TABLE finance_saving_position IS 'Module finance. Saving or investment balances (stock) and contributions (flow).';
