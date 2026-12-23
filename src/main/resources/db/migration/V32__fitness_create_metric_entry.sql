-- V32 fitness: the dated values of a metric (BE-8.23), in the metric's unit; created and deleted, never edited. At
-- most 1000 per metric (checked by the service). The composite FK keeps an entry with a metric of the same owner and
-- is deleted with it; the owner is restricted through fitness_metric. Sensitive (§13).

CREATE TABLE fitness_metric_entry (
    id          UUID           NOT NULL,
    owner_id    UUID           NOT NULL,
    metric_id   UUID           NOT NULL,
    measured_on DATE           NOT NULL,
    value       NUMERIC(12,3)  NOT NULL,
    note        VARCHAR(1000),
    created_at  TIMESTAMPTZ    NOT NULL,
    CONSTRAINT pk_fitness_metric_entry PRIMARY KEY (id),
    CONSTRAINT fk_fitness_metric_entry_metric FOREIGN KEY (owner_id, metric_id)
        REFERENCES fitness_metric (owner_id, id) ON DELETE CASCADE,
    CONSTRAINT ck_fitness_metric_entry_value CHECK (value >= 0)
);
CREATE INDEX ix_fitness_metric_entry_metric_measured ON fitness_metric_entry (metric_id, measured_on DESC);
COMMENT ON TABLE fitness_metric_entry IS 'Module fitness. A dated value of a fitness metric in its unit. Sensitive.';
