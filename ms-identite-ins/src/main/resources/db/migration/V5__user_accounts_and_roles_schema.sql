-- =====================================================================
-- User accounts and role data (every role except PATIENT, which stays in the LOT 3 MPI).
-- Composition: one `users` row per account; roles with extra data have their own table sharing
-- the primary key (user_id = PK + FK to users.id). Mirrors com.g1.msidentiteins.entity
-- (validated with ddl-auto=validate). Instants in UTC (see the DB_URL time-zone parameters).
-- =====================================================================

CREATE TABLE users (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    nom            VARCHAR(80)  NOT NULL,
    prenom         VARCHAR(80)  NOT NULL,
    email          VARCHAR(254) NOT NULL,           -- login identifier, stored lower case
    password_hash  VARCHAR(255) NOT NULL,           -- {bcrypt}... (DelegatingPasswordEncoder)
    telephone      VARCHAR(32)  DEFAULT NULL,
    role           VARCHAR(32)  NOT NULL,           -- com.g1.msidentiteins.entity.Role
    statut_compte  VARCHAR(16)  NOT NULL DEFAULT 'ACTIF',   -- ACTIF | INACTIF
    created_at     DATETIME(6)  NOT NULL,
    updated_at     DATETIME(6)  NOT NULL,
    created_by     VARCHAR(128) DEFAULT NULL,
    updated_by     VARCHAR(128) DEFAULT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email)        -- also the index on users.email
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_users_role ON users (role);

CREATE TABLE agent_agence (
    user_id             BIGINT      NOT NULL,
    matricule_agence    VARCHAR(64) NOT NULL,
    unite_affectation   VARCHAR(32) NOT NULL,       -- AI_GRC | CERTIFICATION_DM_IA
    statut_affectation  VARCHAR(16) NOT NULL,       -- ACTIVE | INACTIVE
    PRIMARY KEY (user_id),
    CONSTRAINT uk_agent_agence_matricule UNIQUE (matricule_agence),
    CONSTRAINT fk_agent_agence_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE membre_comite_certification (
    user_id            BIGINT       NOT NULL,
    matricule_agence   VARCHAR(64)  NOT NULL,
    qualite            VARCHAR(120) NOT NULL,
    date_debut_mandat  DATE         NOT NULL,
    date_fin_mandat    DATE         DEFAULT NULL,
    statut_nomination  VARCHAR(16)  NOT NULL,       -- ACTIVE | INACTIVE
    PRIMARY KEY (user_id),
    CONSTRAINT uk_membre_comite_certification_matricule UNIQUE (matricule_agence),
    CONSTRAINT ck_membre_comite_certification_mandat
        CHECK (date_fin_mandat IS NULL OR date_fin_mandat >= date_debut_mandat),
    CONSTRAINT fk_membre_comite_certification_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE analyste_cert (
    user_id             BIGINT      NOT NULL,
    matricule_cert      VARCHAR(64) NOT NULL,
    equipe_affectation  VARCHAR(32) NOT NULL,       -- EquipeCert name (open-ended list)
    statut_affectation  VARCHAR(16) NOT NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT uk_analyste_cert_matricule UNIQUE (matricule_cert),
    CONSTRAINT fk_analyste_cert_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE medecin (
    user_id       BIGINT       NOT NULL,
    numero_ordre  VARCHAR(32)  DEFAULT NULL,        -- unique when present (NULLs allowed repeatedly)
    specialite    VARCHAR(120) NOT NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT uk_medecin_numero_ordre UNIQUE (numero_ordre),
    CONSTRAINT fk_medecin_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE TABLE declarant_hopital (
    user_id                  BIGINT      NOT NULL,
    matricule_professionnel  VARCHAR(64) NOT NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT uk_declarant_hopital_matricule UNIQUE (matricule_professionnel),
    CONSTRAINT fk_declarant_hopital_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- Établissement affectations of MEDECIN, DECLARANT_HOPITAL and RECEPTIONNISTE accounts.
-- etablissement_id is owned by another service: stored as-is, no foreign key.
CREATE TABLE affectation_etablissement (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    user_id              BIGINT       NOT NULL,
    etablissement_id     VARCHAR(64)  NOT NULL,
    service_affectation  VARCHAR(120) DEFAULT NULL,
    statut               VARCHAR(16)  NOT NULL,     -- ACTIVE | INACTIVE
    PRIMARY KEY (id),
    CONSTRAINT uk_affectation_user_etablissement UNIQUE (user_id, etablissement_id),
    CONSTRAINT fk_affectation_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

CREATE INDEX ix_affectation_etablissement_user ON affectation_etablissement (user_id);
