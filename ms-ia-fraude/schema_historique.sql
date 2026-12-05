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
