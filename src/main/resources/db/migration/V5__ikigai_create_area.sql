-- V5 ikigai: per-owner settings of the seven canonical Life Dimensions (PLAN-DATABASE §6.2, FQ-17).
-- Rows are created lazily per owner (INSERT ... ON CONFLICT DO NOTHING).

CREATE TABLE ikigai_area (
    owner_id    UUID        NOT NULL,
    area_key    VARCHAR(16) NOT NULL,
    label       VARCHAR(60),
    color_token VARCHAR(40),
    sort_order  SMALLINT    NOT NULL,
    hidden      BOOLEAN     NOT NULL DEFAULT false,
    focused     BOOLEAN     NOT NULL DEFAULT false,
    created_at  TIMESTAMPTZ NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL,
    version     BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT pk_ikigai_area PRIMARY KEY (owner_id, area_key),
    CONSTRAINT fk_ikigai_area_owner FOREIGN KEY (owner_id) REFERENCES profile_app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_ikigai_area_key CHECK (area_key IN
        ('CAREER', 'FINANCE', 'HEALTH', 'LOVE', 'PASSION', 'FRIENDSHIP', 'FAMILY')),
    CONSTRAINT ck_ikigai_area_label_not_blank CHECK (label IS NULL OR length(btrim(label)) > 0),
    CONSTRAINT ck_ikigai_area_sort_order CHECK (sort_order >= 0)
);
COMMENT ON TABLE ikigai_area IS 'Module ikigai. Per-owner Life Dimension settings; null label/colour = canonical default.';
