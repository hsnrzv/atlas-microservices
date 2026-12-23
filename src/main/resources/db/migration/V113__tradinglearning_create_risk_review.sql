-- V113 trading learning: periodic risk reviews (project-instruction §6.7, BE-8.65): whether the owner followed their
-- own rules over a period, and the maximum risk per trade the owner set for themselves. Nothing is recommended.

CREATE TABLE trading_risk_review (
    id                         UUID          NOT NULL,
    owner_id                   UUID          NOT NULL,
    reviewed_on                DATE          NOT NULL,
    period_from                DATE          NOT NULL,
    period_to                  DATE          NOT NULL,
    rules_followed             BOOLEAN       NOT NULL,
    max_risk_per_trade_percent NUMERIC(5,2),
    notes                      VARCHAR(4000),
    created_at                 TIMESTAMPTZ   NOT NULL,
    updated_at                 TIMESTAMPTZ   NOT NULL,
    version                    BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT pk_trading_risk_review PRIMARY KEY (id),
    CONSTRAINT fk_trading_risk_review_owner FOREIGN KEY (owner_id)
        REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_trading_risk_review_period CHECK (period_to >= period_from),
    CONSTRAINT ck_trading_risk_review_max_risk CHECK (max_risk_per_trade_percent BETWEEN 0 AND 100)
);
CREATE INDEX ix_trading_risk_review_owner_reviewed ON trading_risk_review (owner_id, reviewed_on DESC);
COMMENT ON TABLE trading_risk_review IS 'Module tradinglearning. A periodic review of the owner''s own risk rules.';
COMMENT ON COLUMN trading_risk_review.max_risk_per_trade_percent IS 'The owner''s own rule (0-100); never suggested.';
