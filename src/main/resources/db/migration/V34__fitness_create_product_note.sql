-- V34 fitness: notes on supplements, equipment and nutrition products (BE-8.25) with an optional cost and how often
-- it is paid. The cost is information only: it never creates a finance item (O-4). Sensitive (§13).

CREATE TABLE fitness_product_note (
    id             UUID           NOT NULL,
    owner_id       UUID           NOT NULL,
    name           VARCHAR(120)   NOT NULL,
    kind           VARCHAR(16)    NOT NULL,
    status         VARCHAR(16)    NOT NULL DEFAULT 'USING',
    cost_amount    NUMERIC(19,4),
    cost_currency  VARCHAR(3),
    cost_frequency VARCHAR(16),
    note           VARCHAR(2000),
    created_at     TIMESTAMPTZ    NOT NULL,
    updated_at     TIMESTAMPTZ    NOT NULL,
    version        BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT pk_fitness_product_note PRIMARY KEY (id),
    CONSTRAINT fk_fitness_product_note_owner FOREIGN KEY (owner_id) REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_fitness_product_note_name_not_blank CHECK (length(btrim(name)) > 0),
    CONSTRAINT ck_fitness_product_note_kind CHECK (kind IN ('SUPPLEMENT', 'EQUIPMENT', 'NUTRITION', 'OTHER')),
    CONSTRAINT ck_fitness_product_note_status CHECK (status IN ('USING', 'CONSIDERING', 'STOPPED')),
    CONSTRAINT ck_fitness_product_note_cost CHECK ((cost_amount IS NULL) = (cost_currency IS NULL)
        AND (cost_amount IS NULL OR cost_amount >= 0)),
    CONSTRAINT ck_fitness_product_note_cost_currency CHECK (cost_currency ~ '^[A-Z]{3}$'),
    CONSTRAINT ck_fitness_product_note_cost_frequency CHECK ((cost_frequency IS NULL) = (cost_amount IS NULL)
        AND (cost_frequency IS NULL OR cost_frequency IN ('ONE_TIME', 'MONTHLY', 'YEARLY')))
);
CREATE INDEX ix_fitness_product_note_owner ON fitness_product_note (owner_id);
COMMENT ON TABLE fitness_product_note IS 'Module fitness. A supplement, equipment or nutrition product the owner notes. Sensitive.';
COMMENT ON COLUMN fitness_product_note.cost_amount IS 'Cost as entered; information only, not part of finance projections (O-4).';
