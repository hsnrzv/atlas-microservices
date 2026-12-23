-- V91 property: the cost items of a candidate (project-instruction §6.3, BE-8.42). ONE_TIME acquisition costs (transfer
-- tax, notary, agent, renovation) and MONTHLY or YEARLY running costs (non-recoverable service charges, maintenance
-- reserve, insurance, property tax), in the candidate's currency. Part of the candidate aggregate: replaced with the
-- candidate's PUT, no own version, deleted with the candidate. The composite FK keeps an item with its owner's
-- candidate. At most 50 per candidate (checked by the service).

CREATE TABLE property_cost_item (
    id           UUID          NOT NULL,
    owner_id     UUID          NOT NULL,
    candidate_id UUID          NOT NULL,
    position     SMALLINT      NOT NULL,
    label        VARCHAR(120)  NOT NULL,
    kind         VARCHAR(16)   NOT NULL,
    amount       NUMERIC(19,4) NOT NULL,
    CONSTRAINT pk_property_cost_item PRIMARY KEY (id),
    CONSTRAINT fk_property_cost_item_candidate FOREIGN KEY (owner_id, candidate_id)
        REFERENCES property_candidate (owner_id, id) ON DELETE CASCADE,
    CONSTRAINT ck_property_cost_item_position CHECK (position >= 0),
    CONSTRAINT ck_property_cost_item_label_not_blank CHECK (length(btrim(label)) > 0),
    CONSTRAINT ck_property_cost_item_kind CHECK (kind IN ('ONE_TIME', 'MONTHLY', 'YEARLY')),
    CONSTRAINT ck_property_cost_item_amount CHECK (amount >= 0)
);
CREATE INDEX ix_property_cost_item_candidate ON property_cost_item (owner_id, candidate_id, position);
COMMENT ON TABLE property_cost_item IS 'Module property. A one-time or running cost of a candidate as the owner assumes it; information only.';
