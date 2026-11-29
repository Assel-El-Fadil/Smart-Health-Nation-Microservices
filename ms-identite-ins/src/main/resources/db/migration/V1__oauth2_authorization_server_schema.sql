-- =====================================================================
-- Spring Authorization Server 1.5 JDBC schema, adapted for MySQL 8.
-- Source: oauth2-registered-client-schema.sql, oauth2-authorization-schema.sql and
-- oauth2-authorization-consent-schema.sql shipped in spring-security-oauth2-authorization-server.
--
-- MySQL adaptations:
--   * blob -> MEDIUMBLOB (16 MB): JWT values, metadata (claims) and attributes (serialized
--     authorization requests/principals) can exceed the 64 KB limit of BLOB.
--   * timestamp -> DATETIME(6): microsecond precision (no rounding of expiry instants) and no
--     year-2038 limit. Instants are written in UTC because the JDBC URL sets
--     preserveInstants=true&connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true
--     (as recommended by the upstream schema files).
--   * Large text settings use TEXT where VARCHAR limits are tight.
--   * Unique index on oauth2_registered_client.client_id (looked up by client_id).
--   * InnoDB + utf8mb4.
-- =====================================================================

CREATE TABLE oauth2_registered_client (
    id                            VARCHAR(100)  NOT NULL,
    client_id                     VARCHAR(100)  NOT NULL,
    client_id_issued_at           DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    client_secret                 VARCHAR(200)  DEFAULT NULL,
    client_secret_expires_at      DATETIME(6)   DEFAULT NULL,
    client_name                   VARCHAR(200)  NOT NULL,
    client_authentication_methods VARCHAR(1000) NOT NULL,
    authorization_grant_types     VARCHAR(1000) NOT NULL,
    redirect_uris                 VARCHAR(1000) DEFAULT NULL,
    post_logout_redirect_uris     VARCHAR(1000) DEFAULT NULL,
    scopes                        VARCHAR(1000) NOT NULL,
    client_settings               TEXT          NOT NULL,
    token_settings                TEXT          NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_oauth2_registered_client_client_id UNIQUE (client_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE oauth2_authorization (
    id                            VARCHAR(100)  NOT NULL,
    registered_client_id          VARCHAR(100)  NOT NULL,
    principal_name                VARCHAR(200)  NOT NULL,
    authorization_grant_type      VARCHAR(100)  NOT NULL,
    authorized_scopes             VARCHAR(1000) DEFAULT NULL,
    attributes                    MEDIUMBLOB    DEFAULT NULL,
    state                         VARCHAR(500)  DEFAULT NULL,
    authorization_code_value      MEDIUMBLOB    DEFAULT NULL,
    authorization_code_issued_at  DATETIME(6)   DEFAULT NULL,
    authorization_code_expires_at DATETIME(6)   DEFAULT NULL,
    authorization_code_metadata   MEDIUMBLOB    DEFAULT NULL,
    access_token_value            MEDIUMBLOB    DEFAULT NULL,
    access_token_issued_at        DATETIME(6)   DEFAULT NULL,
    access_token_expires_at       DATETIME(6)   DEFAULT NULL,
    access_token_metadata         MEDIUMBLOB    DEFAULT NULL,
    access_token_type             VARCHAR(100)  DEFAULT NULL,
    access_token_scopes           VARCHAR(1000) DEFAULT NULL,
    oidc_id_token_value           MEDIUMBLOB    DEFAULT NULL,
    oidc_id_token_issued_at       DATETIME(6)   DEFAULT NULL,
    oidc_id_token_expires_at      DATETIME(6)   DEFAULT NULL,
    oidc_id_token_metadata        MEDIUMBLOB    DEFAULT NULL,
    refresh_token_value           MEDIUMBLOB    DEFAULT NULL,
    refresh_token_issued_at       DATETIME(6)   DEFAULT NULL,
    refresh_token_expires_at      DATETIME(6)   DEFAULT NULL,
    refresh_token_metadata        MEDIUMBLOB    DEFAULT NULL,
    user_code_value               MEDIUMBLOB    DEFAULT NULL,
    user_code_issued_at           DATETIME(6)   DEFAULT NULL,
    user_code_expires_at          DATETIME(6)   DEFAULT NULL,
    user_code_metadata            MEDIUMBLOB    DEFAULT NULL,
    device_code_value             MEDIUMBLOB    DEFAULT NULL,
    device_code_issued_at         DATETIME(6)   DEFAULT NULL,
    device_code_expires_at        DATETIME(6)   DEFAULT NULL,
    device_code_metadata          MEDIUMBLOB    DEFAULT NULL,
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_oauth2_authorization_client_principal
    ON oauth2_authorization (registered_client_id, principal_name);

CREATE TABLE oauth2_authorization_consent (
    registered_client_id VARCHAR(100)  NOT NULL,
    principal_name       VARCHAR(200)  NOT NULL,
    authorities          VARCHAR(1000) NOT NULL,
    PRIMARY KEY (registered_client_id, principal_name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
