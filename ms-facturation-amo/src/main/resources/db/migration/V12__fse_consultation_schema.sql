CREATE TABLE fse_consultation (
    id                  BIGSERIAL PRIMARY KEY,
    fse_id              VARCHAR(64)   NOT NULL UNIQUE,
    consultation_id     VARCHAR(64)   NOT NULL,
    idempotency_key     VARCHAR(128)  NOT NULL,
    payload_hash        CHAR(64)      NOT NULL,
    source_system       VARCHAR(32)   NOT NULL DEFAULT 'DPI_CONSULTATION',
    ins                 VARCHAR(64)   NOT NULL,
    encounter_id        VARCHAR(64),
    date_consultation   DATE          NOT NULL,
    code_ngap           VARCHAR(32)   NOT NULL,
    montant_facture     NUMERIC(12,2) NOT NULL CHECK (montant_facture >= 0),
    establishment_code  VARCHAR(64),
    organisme_amo       VARCHAR(32),
    inpe_praticien      VARCHAR(32)   NOT NULL,
    statut_fse          VARCHAR(24)   NOT NULL,
    statut_liquidation  VARCHAR(32),
    error_code          VARCHAR(32),
    liquidation_id      VARCHAR(64),
    base_tnr            NUMERIC(12,2),
    taux_amo_applique   NUMERIC(6,4),
    part_amo_remboursee NUMERIC(12,2),
    reste_a_charge      NUMERIC(12,2),
    mode                VARCHAR(16)   NOT NULL DEFAULT 'REAL',
    correlation_id      VARCHAR(64),
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uk_fse_consultation_source_idempotency UNIQUE (source_system, idempotency_key)
);

CREATE INDEX ix_fse_consultation_ins ON fse_consultation (ins);
CREATE INDEX ix_fse_consultation_inpe ON fse_consultation (inpe_praticien);
CREATE INDEX ix_fse_consultation_created_at ON fse_consultation (created_at);
