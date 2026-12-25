-- V120 browser sessions of the web BFF (Phase 9, bff-session.md §2.4, BE-9.02). Spring Session JDBC 4.2.0's
-- schema-postgresql.sql with two changes: names follow PLAN-DATABASE §4 (Spring Session's queries do not use them),
-- and attribute values are JSON (jsonb) instead of Java serialization (BFF-4). Framework tables: no owner FK.

CREATE TABLE spring_session (
    primary_id            CHAR(36)     NOT NULL,
    session_id            CHAR(36)     NOT NULL,
    creation_time         BIGINT       NOT NULL,
    last_access_time      BIGINT       NOT NULL,
    max_inactive_interval INT          NOT NULL,
    expiry_time           BIGINT       NOT NULL,
    principal_name        VARCHAR(100),
    CONSTRAINT pk_spring_session PRIMARY KEY (primary_id)
);
CREATE UNIQUE INDEX ux_spring_session_session_id ON spring_session (session_id);
CREATE INDEX ix_spring_session_expiry_time ON spring_session (expiry_time);
CREATE INDEX ix_spring_session_principal_name ON spring_session (principal_name);
COMMENT ON TABLE spring_session IS 'Framework (Spring Session JDBC). One row per browser session; deleted at logout, '
    'on timeout by the per-minute clean-up, and (later) with the owner''s account.';
COMMENT ON COLUMN spring_session.creation_time IS 'Epoch milliseconds; also the start of the absolute lifetime.';
COMMENT ON COLUMN spring_session.last_access_time IS 'Epoch milliseconds.';
COMMENT ON COLUMN spring_session.max_inactive_interval IS 'Idle timeout in seconds.';
COMMENT ON COLUMN spring_session.expiry_time IS 'Epoch milliseconds: last_access_time plus the idle timeout.';
COMMENT ON COLUMN spring_session.principal_name IS 'Logical reference: the owner''s subject claim (profile_app_user.subject); NULL before sign-in.';

CREATE TABLE spring_session_attributes (
    session_primary_id CHAR(36)     NOT NULL,
    attribute_name     VARCHAR(200) NOT NULL,
    attribute_bytes    JSONB        NOT NULL,
    CONSTRAINT pk_spring_session_attributes PRIMARY KEY (session_primary_id, attribute_name),
    CONSTRAINT fk_spring_session_attributes_session FOREIGN KEY (session_primary_id)
        REFERENCES spring_session (primary_id) ON DELETE CASCADE
);
COMMENT ON TABLE spring_session_attributes IS 'Framework (Spring Session JDBC). Session attributes: the security context '
    'with the ID token, and during sign-in the authorization request and the return path. No access or refresh token.';
COMMENT ON COLUMN spring_session_attributes.attribute_bytes IS 'JSON written by Jackson with Spring Security''s '
    'allow-listed type information; the column keeps Spring Session''s name.';
