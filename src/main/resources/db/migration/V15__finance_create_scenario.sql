-- V15 finance: named scenarios (selected goal impacts + assumption notes) for the projection's scenario switch
-- (project-instruction §7.3). PLAN-DATABASE §6.3.

CREATE TABLE finance_scenario (
    id               UUID          NOT NULL,
    owner_id         UUID          NOT NULL,
    name             VARCHAR(200)  NOT NULL,
    assumption_notes VARCHAR(4000),
    created_at       TIMESTAMPTZ   NOT NULL,
    updated_at       TIMESTAMPTZ   NOT NULL,
    version          BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT pk_finance_scenario PRIMARY KEY (id),
    CONSTRAINT uq_finance_scenario_owner_id_id UNIQUE (owner_id, id),
    CONSTRAINT fk_finance_scenario_owner FOREIGN KEY (owner_id) REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_finance_scenario_name_not_blank CHECK (length(btrim(name)) > 0)
);
CREATE UNIQUE INDEX ux_finance_scenario_owner_name ON finance_scenario (owner_id, lower(name));
COMMENT ON TABLE finance_scenario IS 'Module finance. A named selection of goal impacts with assumption notes.';

CREATE TABLE finance_scenario_impact (
    scenario_id UUID NOT NULL,
    impact_id   UUID NOT NULL,
    owner_id    UUID NOT NULL,
    CONSTRAINT pk_finance_scenario_impact PRIMARY KEY (scenario_id, impact_id),
    -- Both composite keys carry the owner, so a scenario can only select the owner's own impacts.
    CONSTRAINT fk_finance_scenario_impact_scenario FOREIGN KEY (owner_id, scenario_id)
        REFERENCES finance_scenario (owner_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_finance_scenario_impact_impact FOREIGN KEY (owner_id, impact_id)
        REFERENCES finance_goal_impact (owner_id, id) ON DELETE CASCADE
);
CREATE INDEX ix_finance_scenario_impact_impact ON finance_scenario_impact (impact_id);
COMMENT ON TABLE finance_scenario_impact IS 'Module finance. The impacts a scenario selects; removed with the impact.';
