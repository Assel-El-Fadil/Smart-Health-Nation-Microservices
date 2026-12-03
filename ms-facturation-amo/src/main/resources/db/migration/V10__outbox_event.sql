-- ============================================================
-- V10 — Transactional outbox for fse.validee (Membre 4).
-- Reserved version range: V10–V11.
-- Drop the strict CHECK on statut_fse so PAID/REJECTED can be
-- written by the payment consumer (Step 3 / V11).
-- ============================================================

-- Allow PAID and REJECTED in addition to the original three values.
-- The original V1 schema has no explicit CHECK on statut_fse, so this
-- ALTER is a no-op guard; kept for future compatibility if a CHECK is added.
-- (PostgreSQL 16 — constraint only added if it does not exist.)
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE constraint_name = 'ck_fse_pharmacy_statut_fse'
          AND table_name      = 'fse_pharmacy'
    ) THEN
        -- No constraint to relax; nothing to do.
        NULL;
    ELSE
        ALTER TABLE fse_pharmacy DROP CONSTRAINT ck_fse_pharmacy_statut_fse;
        ALTER TABLE fse_pharmacy
            ADD CONSTRAINT ck_fse_pharmacy_statut_fse
            CHECK (statut_fse IN ('RECUE','VALIDEE','REJETEE','PAID','REJECTED'));
    END IF;
END;
$$;

-- Outbox table: one row per domain event to be relayed to Kafka.
CREATE TABLE outbox_event (
    id             UUID          PRIMARY KEY,
    aggregate_type VARCHAR(64)   NOT NULL,       -- e.g. 'FsePharmacy'
    aggregate_id   VARCHAR(64)   NOT NULL,       -- fse_id
    event_type     VARCHAR(64)   NOT NULL,       -- e.g. 'fse.validee'
    version        INT           NOT NULL DEFAULT 1,
    payload        JSONB         NOT NULL,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    published_at   TIMESTAMPTZ,                 -- NULL = not yet relayed
    attempts       INT           NOT NULL DEFAULT 0,
    last_error     TEXT
);

-- Partial index used by the relay poller: only unpublished rows.
CREATE INDEX ix_outbox_event_unpublished
    ON outbox_event (created_at)
    WHERE published_at IS NULL;
