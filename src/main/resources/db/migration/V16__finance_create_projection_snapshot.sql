-- V16 finance: stored projections with the inputs, assumption set and calculation version they were generated with
-- (project-instruction §12.4). A cache with provenance, never the source of truth. PLAN-DATABASE §6.3.

CREATE TABLE finance_projection_snapshot (
    id                  UUID         NOT NULL,
    owner_id            UUID         NOT NULL,
    label               VARCHAR(200),
    scenario_id         UUID,
    scenario_name       VARCHAR(200),
    period_from         DATE         NOT NULL,
    months              SMALLINT     NOT NULL,
    calculation_version VARCHAR(20)  NOT NULL,
    inputs              JSONB        NOT NULL,
    result              JSONB        NOT NULL,
    generated_at        TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_finance_projection_snapshot PRIMARY KEY (id),
    CONSTRAINT fk_finance_projection_snapshot_owner FOREIGN KEY (owner_id)
        REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    -- Deleting the scenario keeps the snapshot (with the copied scenario name).
    CONSTRAINT fk_finance_projection_snapshot_scenario FOREIGN KEY (owner_id, scenario_id)
        REFERENCES finance_scenario (owner_id, id) ON DELETE SET NULL (scenario_id),
    CONSTRAINT ck_finance_projection_snapshot_label_not_blank CHECK (label IS NULL OR length(btrim(label)) > 0),
    CONSTRAINT ck_finance_projection_snapshot_scenario_name CHECK (scenario_id IS NULL OR scenario_name IS NOT NULL),
    CONSTRAINT ck_finance_projection_snapshot_period_from CHECK (extract(DAY FROM period_from) = 1),
    CONSTRAINT ck_finance_projection_snapshot_months CHECK (months BETWEEN 1 AND 120),
    CONSTRAINT ck_finance_projection_snapshot_calculation_version
        CHECK (length(btrim(calculation_version)) > 0)
);
CREATE INDEX ix_finance_projection_snapshot_owner_generated ON finance_projection_snapshot (owner_id, generated_at DESC);
COMMENT ON TABLE finance_projection_snapshot IS 'Module finance. Immutable projection results with provenance; the latest 12 per owner and scenario are kept.';
