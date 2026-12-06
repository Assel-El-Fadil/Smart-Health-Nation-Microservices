CREATE TABLE IF NOT EXISTS soumission (
    session TEXT NOT NULL,
    fse_id TEXT NOT NULL,
    empreinte TEXT NOT NULL,
    resultat TEXT NOT NULL,
    PRIMARY KEY (session, fse_id)
);

CREATE TABLE IF NOT EXISTS evenement_fse (
    session TEXT NOT NULL,
    event_id TEXT NOT NULL,
    fse_id TEXT NOT NULL,
    PRIMARY KEY (session, event_id)
);

CREATE TABLE IF NOT EXISTS acte_facture (
    session TEXT NOT NULL,
    consultation TEXT NOT NULL,
    acte TEXT NOT NULL,
    fse_id TEXT NOT NULL,
    PRIMARY KEY (session, consultation, acte)
);

CREATE TABLE IF NOT EXISTS acte_frequence (
    session TEXT NOT NULL,
    ins TEXT NOT NULL,
    praticien TEXT NOT NULL,
    acte TEXT NOT NULL,
    date_soin TEXT NOT NULL,
    consultation TEXT NOT NULL,
    fse_id TEXT NOT NULL,
    PRIMARY KEY (session, ins, praticien, acte, date_soin, consultation)
);

CREATE TABLE IF NOT EXISTS dossier_fraude (
    id TEXT PRIMARY KEY,
    fse_id TEXT NOT NULL UNIQUE,
    statut TEXT NOT NULL CHECK (statut IN ('PENDING_REVIEW', 'APPROVED', 'REJECTED', 'AUTO_APPROVED')),
    evaluation TEXT NOT NULL,
    montant TEXT,
    cree_le TEXT NOT NULL,
    decide_le TEXT,
    decide_par TEXT,
    justification TEXT
);

CREATE INDEX IF NOT EXISTS dossier_fraude_statut_idx ON dossier_fraude (statut, cree_le, id);

CREATE TABLE IF NOT EXISTS fraude_outbox (
    id TEXT PRIMARY KEY,
    fse_id TEXT NOT NULL,
    topic TEXT NOT NULL,
    evenement TEXT NOT NULL,
    cree_le TEXT NOT NULL,
    publie_le TEXT
);

CREATE INDEX IF NOT EXISTS fraude_outbox_pending_idx
    ON fraude_outbox (cree_le, id) WHERE publie_le IS NULL;
