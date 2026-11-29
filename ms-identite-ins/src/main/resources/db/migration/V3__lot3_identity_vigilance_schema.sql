-- =====================================================================
-- LOT 3: MPI patient identity, local identifiers (IPP), identity merge/split audit log,
-- Law 09-08 consent fallback registry, DGSN simulator data.
-- Mirrors the JPA entities in com.g1.msidentiteins.entity (validated with ddl-auto=validate).
-- Instants are stored in UTC (see the time-zone parameters of DB_URL).
-- =====================================================================

-- MPI master identity (shared with LOT 2, which owns POST /ins/match on this table).
CREATE TABLE patient (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    ins              VARCHAR(64)  NOT NULL,
    cnie             VARCHAR(16)  DEFAULT NULL,
    nom              VARCHAR(80)  NOT NULL,
    prenom           VARCHAR(80)  NOT NULL,
    date_naissance   DATE         DEFAULT NULL,
    sexe             VARCHAR(16)  DEFAULT NULL,
    statut           VARCHAR(24)  NOT NULL,          -- PROVISOIRE | VALIDEE | QUALIFIEE | FUSIONNEE
    merged_into_ins  VARCHAR(64)  DEFAULT NULL,
    organisme_amo    VARCHAR(32)  DEFAULT NULL,
    droits_ouverts   BIT(1)       NOT NULL DEFAULT b'0',
    statut_ald       BIT(1)       NOT NULL DEFAULT b'0',
    PRIMARY KEY (id),
    CONSTRAINT uk_patient_ins UNIQUE (ins)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_patient_cnie ON patient (cnie);

-- Local identifiers (IPP) per establishment, attached to a master identity.
CREATE TABLE local_identifier (
    id                  BIGINT      NOT NULL AUTO_INCREMENT,
    establishment_code  VARCHAR(64) NOT NULL,
    ipp                 VARCHAR(64) NOT NULL,
    patient_id          BIGINT      NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_local_identifier_establishment_ipp UNIQUE (establishment_code, ipp),
    CONSTRAINT fk_local_identifier_patient FOREIGN KEY (patient_id) REFERENCES patient (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Audit trail of identity merges/splits (idempotent replays read it).
CREATE TABLE identity_merge_log (
    id                BIGINT        NOT NULL AUTO_INCREMENT,
    action            VARCHAR(16)   NOT NULL,        -- MERGE | SPLIT
    source_ins        VARCHAR(64)   NOT NULL,
    target_ins        VARCHAR(64)   NOT NULL,
    motif             VARCHAR(255)  NOT NULL,
    acteur            VARCHAR(80)   NOT NULL,
    transferred_ipps  VARCHAR(1024) DEFAULT NULL,
    created_at        DATETIME(6)   NOT NULL,
    PRIMARY KEY (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_identity_merge_log_source ON identity_merge_log (source_ins);
CREATE INDEX ix_identity_merge_log_target ON identity_merge_log (target_ins);

-- Law 09-08 consent fallback registry (one row per INS).
CREATE TABLE consent_record (
    ins                  VARCHAR(64) NOT NULL,
    care_allowed         BIT(1)      NOT NULL DEFAULT b'0',
    ai_training_allowed  BIT(1)      NOT NULL DEFAULT b'0',
    source               VARCHAR(24) NOT NULL,       -- G1_FALLBACK | G5_EXCHANGE
    updated_by           VARCHAR(80) DEFAULT NULL,
    updated_at           DATETIME(6) NOT NULL,
    PRIMARY KEY (ins)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Trusted third-party (DGSN) simulator data.
CREATE TABLE dgsn_citizen (
    cnie            VARCHAR(16) NOT NULL,
    status          VARCHAR(16) NOT NULL,            -- VALID | STOLEN | NOT_FOUND
    nom             VARCHAR(80) DEFAULT NULL,
    prenom          VARCHAR(80) DEFAULT NULL,
    date_naissance  DATE        DEFAULT NULL,
    sexe            VARCHAR(16) DEFAULT NULL,
    PRIMARY KEY (cnie)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;
