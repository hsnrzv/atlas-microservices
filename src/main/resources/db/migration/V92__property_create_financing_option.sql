-- V92 property: the financing options of a candidate (project-instruction §6.3, BE-8.42): a loan the owner considers,
-- with principal, nominal annual interest, term and repayment type (ANNUITY or INTEREST_ONLY). At most one option of a
-- candidate is selected; the evaluation uses it by default. Part of the candidate aggregate like the cost items. At
-- most 10 per candidate (checked by the service). No offer is looked up and no rate is suggested.

CREATE TABLE property_financing_option (
    id                      UUID          NOT NULL,
    owner_id                UUID          NOT NULL,
    candidate_id            UUID          NOT NULL,
    position                SMALLINT      NOT NULL,
    label                   VARCHAR(120)  NOT NULL,
    principal               NUMERIC(19,4) NOT NULL,
    annual_interest_percent NUMERIC(6,3)  NOT NULL,
    term_months             INTEGER       NOT NULL,
    repayment               VARCHAR(16)   NOT NULL,
    selected                BOOLEAN       NOT NULL DEFAULT FALSE,
    CONSTRAINT pk_property_financing_option PRIMARY KEY (id),
    CONSTRAINT fk_property_financing_option_candidate FOREIGN KEY (owner_id, candidate_id)
        REFERENCES property_candidate (owner_id, id) ON DELETE CASCADE,
    CONSTRAINT ck_property_financing_option_position CHECK (position >= 0),
    CONSTRAINT ck_property_financing_option_label_not_blank CHECK (length(btrim(label)) > 0),
    CONSTRAINT ck_property_financing_option_principal CHECK (principal > 0),
    CONSTRAINT ck_property_financing_option_interest CHECK (annual_interest_percent BETWEEN 0 AND 30),
    CONSTRAINT ck_property_financing_option_term CHECK (term_months BETWEEN 1 AND 600),
    CONSTRAINT ck_property_financing_option_repayment CHECK (repayment IN ('ANNUITY', 'INTEREST_ONLY'))
);
CREATE INDEX ix_property_financing_option_candidate ON property_financing_option (owner_id, candidate_id, position);
CREATE UNIQUE INDEX ux_property_financing_option_selected ON property_financing_option (candidate_id) WHERE selected;
COMMENT ON TABLE property_financing_option IS 'Module property. A loan option the owner considers for a candidate; at most one is selected.';
COMMENT ON COLUMN property_financing_option.annual_interest_percent IS 'Nominal annual interest rate in percent as entered (0-30).';
