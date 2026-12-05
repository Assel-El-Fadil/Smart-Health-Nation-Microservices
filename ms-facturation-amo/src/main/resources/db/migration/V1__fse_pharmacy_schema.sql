CREATE TABLE fse_pharmacy (
    id                     BIGSERIAL PRIMARY KEY,
    fse_id                 VARCHAR(64)   NOT NULL UNIQUE,
    dispensation_id        VARCHAR(64)   NOT NULL,
    idempotency_key        VARCHAR(128)  NOT NULL,
    payload_hash           CHAR(64)      NOT NULL,       -- SHA-256 du payload canonique
    source_system          VARCHAR(32)   NOT NULL DEFAULT 'PHARMACY_SENTINEL',
    ins                    VARCHAR(64)   NOT NULL,
    prescription_reference VARCHAR(64)   NOT NULL,
    date_dispensation      DATE          NOT NULL,
    code_produit           VARCHAR(32)   NOT NULL,
    quantite               INTEGER       NOT NULL CHECK (quantite > 0),
    montant_facture        NUMERIC(12,2) NOT NULL CHECK (montant_facture >= 0),
    establishment_code     VARCHAR(64),
    organisme_amo          VARCHAR(32),
    inpe_pharmacien        VARCHAR(32),
    statut_fse             VARCHAR(24)   NOT NULL,       -- RECUE|VALIDEE|REJETEE
    statut_liquidation     VARCHAR(32),                  -- enum UI / Membre 6
    error_code             VARCHAR(32),
    liquidation_id         VARCHAR(64),
    base_tnr               NUMERIC(12,2),
    taux_amo_applique      NUMERIC(6,4),
    part_amo_remboursee    NUMERIC(12,2),
    reste_a_charge         NUMERIC(12,2),
    mode                   VARCHAR(16)   NOT NULL DEFAULT 'REAL', -- REAL | STUB
    correlation_id         VARCHAR(64),
    created_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uk_fse_pharmacy_source_idempotency UNIQUE (source_system, idempotency_key)
);
CREATE INDEX ix_fse_pharmacy_ins ON fse_pharmacy (ins);
CREATE INDEX ix_fse_pharmacy_prescription ON fse_pharmacy (prescription_reference);
CREATE INDEX ix_fse_pharmacy_created_at ON fse_pharmacy (created_at);
