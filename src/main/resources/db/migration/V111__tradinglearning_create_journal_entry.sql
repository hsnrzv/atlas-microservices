-- V111 trading learning: the journal (project-instruction §6.7, BE-8.62): study notes, reflections and rule changes,
-- optionally with the minutes studied (phase-8 O-2) and the topic they belong to. Deleting a topic keeps its entries
-- and only clears topic_id (ON DELETE SET NULL with a column list, PostgreSQL 15+); the entry's version is not
-- increased because the topic reference is informational.

CREATE TABLE trading_journal_entry (
    id            UUID          NOT NULL,
    owner_id      UUID          NOT NULL,
    occurred_on   DATE          NOT NULL,
    kind          VARCHAR(16)   NOT NULL,
    title         VARCHAR(160)  NOT NULL,
    body          VARCHAR(8000),
    study_minutes INTEGER,
    topic_id      UUID,
    created_at    TIMESTAMPTZ   NOT NULL,
    updated_at    TIMESTAMPTZ   NOT NULL,
    version       BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT pk_trading_journal_entry PRIMARY KEY (id),
    CONSTRAINT fk_trading_journal_entry_owner FOREIGN KEY (owner_id)
        REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    -- The composite key carries the owner, so an entry can only reference the owner's own topics.
    CONSTRAINT fk_trading_journal_entry_topic FOREIGN KEY (owner_id, topic_id)
        REFERENCES trading_topic (owner_id, id) ON DELETE SET NULL (topic_id),
    CONSTRAINT ck_trading_journal_entry_kind CHECK (kind IN ('STUDY', 'REFLECTION', 'RULE_CHANGE', 'OTHER')),
    CONSTRAINT ck_trading_journal_entry_title_not_blank CHECK (length(btrim(title)) > 0),
    CONSTRAINT ck_trading_journal_entry_study_minutes CHECK (study_minutes BETWEEN 1 AND 1440)
);
CREATE INDEX ix_trading_journal_entry_owner_occurred ON trading_journal_entry (owner_id, occurred_on DESC);
CREATE INDEX ix_trading_journal_entry_owner_topic ON trading_journal_entry (owner_id, topic_id);
COMMENT ON TABLE trading_journal_entry IS 'Module tradinglearning. A study note, reflection or rule change with optional study minutes.';
