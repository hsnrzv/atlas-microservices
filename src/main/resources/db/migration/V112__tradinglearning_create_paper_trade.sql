-- V112 trading learning: the trade log (project-instruction §6.7, BE-8.63): paper trades, or real trades written down
-- for review (mode REAL is a journal record only). The instrument is free text; prices, quantities and fees are what
-- the owner entered; nothing is fetched or priced. Results are derived on read and are information only: they never
-- enter finance, projections or the dashboard (phase-8 O-4). Deleting a topic only clears topic_id.

CREATE TABLE trading_paper_trade (
    id          UUID           NOT NULL,
    owner_id    UUID           NOT NULL,
    mode        VARCHAR(8)     NOT NULL,
    instrument  VARCHAR(60)    NOT NULL,
    direction   VARCHAR(8)     NOT NULL,
    opened_on   DATE           NOT NULL,
    closed_on   DATE,
    entry_price NUMERIC(19,6)  NOT NULL,
    exit_price  NUMERIC(19,6),
    quantity    NUMERIC(19,6)  NOT NULL,
    stop_price  NUMERIC(19,6),
    fees        NUMERIC(19,4),
    currency    VARCHAR(3)     NOT NULL,
    setup       VARCHAR(160),
    rationale   VARCHAR(4000),
    lessons     VARCHAR(4000),
    topic_id    UUID,
    created_at  TIMESTAMPTZ    NOT NULL,
    updated_at  TIMESTAMPTZ    NOT NULL,
    version     BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT pk_trading_paper_trade PRIMARY KEY (id),
    CONSTRAINT fk_trading_paper_trade_owner FOREIGN KEY (owner_id)
        REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT fk_trading_paper_trade_topic FOREIGN KEY (owner_id, topic_id)
        REFERENCES trading_topic (owner_id, id) ON DELETE SET NULL (topic_id),
    CONSTRAINT ck_trading_paper_trade_mode CHECK (mode IN ('PAPER', 'REAL')),
    CONSTRAINT ck_trading_paper_trade_direction CHECK (direction IN ('LONG', 'SHORT')),
    CONSTRAINT ck_trading_paper_trade_instrument_not_blank CHECK (length(btrim(instrument)) > 0),
    CONSTRAINT ck_trading_paper_trade_closed CHECK ((closed_on IS NULL) = (exit_price IS NULL)),
    CONSTRAINT ck_trading_paper_trade_closed_after_opened CHECK (closed_on >= opened_on),
    CONSTRAINT ck_trading_paper_trade_entry_price CHECK (entry_price > 0),
    CONSTRAINT ck_trading_paper_trade_exit_price CHECK (exit_price > 0),
    CONSTRAINT ck_trading_paper_trade_quantity CHECK (quantity > 0),
    CONSTRAINT ck_trading_paper_trade_stop_price CHECK (stop_price > 0),
    CONSTRAINT ck_trading_paper_trade_stop_side CHECK (stop_price IS NULL
        OR (direction = 'LONG' AND stop_price < entry_price)
        OR (direction = 'SHORT' AND stop_price > entry_price)),
    CONSTRAINT ck_trading_paper_trade_fees CHECK (fees >= 0),
    CONSTRAINT ck_trading_paper_trade_currency CHECK (currency ~ '^[A-Z]{3}$')
);
CREATE INDEX ix_trading_paper_trade_owner_opened ON trading_paper_trade (owner_id, opened_on DESC);
CREATE INDEX ix_trading_paper_trade_owner_topic ON trading_paper_trade (owner_id, topic_id);
COMMENT ON TABLE trading_paper_trade IS 'Module tradinglearning. A paper trade, or a real trade written down for review; a learning record, not advice.';
COMMENT ON COLUMN trading_paper_trade.instrument IS 'Free text as entered; never looked up or priced.';
COMMENT ON COLUMN trading_paper_trade.fees IS 'In the trade currency; results derived from the trade are information only, never part of finance.';
