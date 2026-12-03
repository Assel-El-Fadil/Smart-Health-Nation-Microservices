-- ============================================================
-- V11 — Payment trace & idempotent event deduplication (Membre 4).
-- Reserved version range: V10–V11.
-- ============================================================

CREATE TABLE processed_event (
    event_id     UUID        PRIMARY KEY,
    event_type   VARCHAR(64) NOT NULL,
    processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE payment_trace (
    id                BIGSERIAL     PRIMARY KEY,
    fse_id            VARCHAR(64)   NOT NULL,
    payment_reference VARCHAR(128)  NOT NULL UNIQUE,
    status            VARCHAR(24)   NOT NULL,       -- PAID | REJECTED
    montant           NUMERIC(12,2),
    motif             TEXT,
    event_id          UUID          NOT NULL,
    processed_at      TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX ix_payment_trace_fse_id ON payment_trace (fse_id);
