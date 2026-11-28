-- V2 profile: the internal owner (mapped from the IdP issuer + subject), preferences and optional personal context.
-- PLAN-DATABASE §6.2 (profile), ADR-0005.

CREATE TABLE profile_app_user (
    id           UUID         NOT NULL,
    issuer       VARCHAR(255) NOT NULL,
    subject      VARCHAR(255) NOT NULL,
    display_name VARCHAR(100),
    created_at   TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL,
    version      BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_profile_app_user PRIMARY KEY (id),
    CONSTRAINT uq_profile_app_user_issuer_subject UNIQUE (issuer, subject),
    CONSTRAINT ck_profile_app_user_display_name_not_blank
        CHECK (display_name IS NULL OR length(btrim(display_name)) > 0)
);
COMMENT ON TABLE profile_app_user IS 'Module profile. The owner (owner_id everywhere); created just in time per (issuer, subject).';

CREATE TABLE profile_preferences (
    owner_id           UUID        NOT NULL,
    locale             VARCHAR(35) NOT NULL,
    timezone           VARCHAR(64) NOT NULL,
    currency           VARCHAR(3)  NOT NULL,
    week_start         VARCHAR(9)  NOT NULL,
    measurement_system VARCHAR(8)  NOT NULL,
    theme              VARCHAR(6)  NOT NULL,
    CONSTRAINT pk_profile_preferences PRIMARY KEY (owner_id),
    CONSTRAINT fk_profile_preferences_owner FOREIGN KEY (owner_id)
        REFERENCES profile_app_user (id) ON DELETE CASCADE,
    CONSTRAINT ck_profile_preferences_currency CHECK (currency ~ '^[A-Z]{3}$'),
    CONSTRAINT ck_profile_preferences_week_start CHECK (week_start IN
        ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')),
    CONSTRAINT ck_profile_preferences_measurement_system CHECK (measurement_system IN ('METRIC', 'IMPERIAL')),
    CONSTRAINT ck_profile_preferences_theme CHECK (theme IN ('SYSTEM', 'LIGHT', 'DARK'))
);
COMMENT ON TABLE profile_preferences IS 'Module profile. Display and unit preferences (1:1 with profile_app_user).';
COMMENT ON COLUMN profile_preferences.locale IS 'BCP 47 language tag, validated in the application.';
COMMENT ON COLUMN profile_preferences.timezone IS 'IANA time zone ID, validated in the application.';

CREATE TABLE profile_personal_context (
    owner_id            UUID         NOT NULL,
    height_value        NUMERIC(5, 1),
    height_unit         VARCHAR(4),
    weight_value        NUMERIC(5, 1),
    weight_unit         VARCHAR(4),
    relationship_status VARCHAR(32),
    CONSTRAINT pk_profile_personal_context PRIMARY KEY (owner_id),
    CONSTRAINT fk_profile_personal_context_owner FOREIGN KEY (owner_id)
        REFERENCES profile_app_user (id) ON DELETE CASCADE,
    CONSTRAINT ck_profile_personal_context_height CHECK ((height_value IS NULL) = (height_unit IS NULL)),
    CONSTRAINT ck_profile_personal_context_height_value CHECK (height_value > 0),
    CONSTRAINT ck_profile_personal_context_height_unit CHECK (height_unit IN ('CM', 'IN')),
    CONSTRAINT ck_profile_personal_context_weight CHECK ((weight_value IS NULL) = (weight_unit IS NULL)),
    CONSTRAINT ck_profile_personal_context_weight_value CHECK (weight_value > 0),
    CONSTRAINT ck_profile_personal_context_weight_unit CHECK (weight_unit IN ('KG', 'LB')),
    CONSTRAINT ck_profile_personal_context_relationship_status CHECK (relationship_status IN
        ('SINGLE', 'IN_RELATIONSHIP', 'MARRIED_OR_CIVIL_PARTNERSHIP', 'SEPARATED_OR_DIVORCED', 'WIDOWED', 'OTHER'))
);
COMMENT ON TABLE profile_personal_context IS 'Module profile. Optional, minimal personal context (all columns optional).';
