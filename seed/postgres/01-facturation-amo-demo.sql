-- ============================================================================
-- Seed de démonstration idempotent pour ms-facturation-amo (PostgreSQL 16 — facturation_amo)
-- Respecte les contraintes Flyway V1, V10 (statut_fse élargi à PAID/REJECTED) et V11.
-- Données 100 % fictives. Sûr à réexécuter (ON CONFLICT DO NOTHING).
--
-- FSE prêtes pour la démo du consommateur Kafka paiement.ordonne :
--   - FSE-DEMO-VAL-001 (statut_fse = 'VALIDEE', CNSS 70 %, 250.00 MAD) -> cible démo PAID
--   - FSE-DEMO-VAL-002 (statut_fse = 'VALIDEE', CNOPS ALD 100 %, 300.00 MAD) -> cible démo REJECTED
-- ============================================================================

INSERT INTO fse_pharmacy (
    fse_id, dispensation_id, idempotency_key, payload_hash, source_system,
    ins, prescription_reference, date_dispensation, code_produit,
    quantite, montant_facture, establishment_code, organisme_amo, inpe_pharmacien,
    statut_fse, statut_liquidation, error_code, liquidation_id,
    base_tnr, taux_amo_applique, part_amo_remboursee, reste_a_charge,
    mode, correlation_id
) VALUES
    (
        'FSE-DEMO-VAL-001', 'DISP-DEMO-VAL-001', 'DISP-DEMO-VAL-001', repeat('1', 64), 'PHARMACY_SENTINEL',
        'INS-MA-2026-88492014', 'ORD-2026-10001', DATE '2026-11-20', 'PHARM-300',
        1, 250.00, 'PHARMACIE_RABAT_014', 'CNSS', 'INPE-PH-00881',
        'VALIDEE', 'EN_COURS_ANALYSE_IA', NULL, 'LIQ-DEMO-001',
        150.00, 0.7000, 105.00, 145.00,
        'REAL', 'seed-corr-val-001'
    ),
    (
        'FSE-DEMO-VAL-002', 'DISP-DEMO-VAL-002', 'DISP-DEMO-VAL-002', repeat('2', 64), 'PHARMACY_SENTINEL',
        'INS-MA-2026-77120345', 'ORD-2026-10002', DATE '2026-11-21', 'PHARM-300',
        2, 300.00, 'PHARMACIE_FES_007', 'CNOPS', 'INPE-PH-00912',
        'VALIDEE', 'EN_COURS_ANALYSE_IA', NULL, 'LIQ-DEMO-002',
        300.00, 1.0000, 300.00, 0.00,
        'REAL', 'seed-corr-val-002'
    ),
    (
        'FSE-DEMO-REC-003', 'DISP-DEMO-REC-003', 'DISP-DEMO-REC-003', repeat('3', 64), 'PHARMACY_SENTINEL',
        'INS-MA-2026-66310982', 'ORD-2026-10003', DATE '2026-11-22', 'CIP-3400930123456',
        1, 85.00, 'PHARMACIE_TANGER_003', 'CNSS', 'INPE-PH-00774',
        'RECUE', 'EN_ATTENTE_LIQUIDATION', NULL, NULL,
        NULL, NULL, NULL, NULL,
        'STUB', 'seed-corr-rec-003'
    ),
    (
        'FSE-DEMO-REJ-004', 'DISP-DEMO-REJ-004', 'DISP-DEMO-REJ-004', repeat('4', 64), 'PHARMACY_SENTINEL',
        'INS-MA-2026-55901122', 'ORD-2026-10004', DATE '2026-11-23', 'CIP-3400930123456',
        1, 60.00, 'PHARMACIE_CASA_019', 'CNOPS', 'INPE-PH-00552',
        'REJETEE', 'REJETEE', 'DROITS_FERMES', NULL,
        NULL, NULL, NULL, NULL,
        'REAL', 'seed-corr-rej-004'
    ),
    (
        'FSE-DEMO-PAID-005', 'DISP-DEMO-PAID-005', 'DISP-DEMO-PAID-005', repeat('5', 64), 'PHARMACY_SENTINEL',
        'INS-MA-2026-66310982', 'ORD-2026-10005', DATE '2026-11-18', 'BIO-120',
        1, 120.00, 'PHARMACIE_TANGER_003', 'CNSS', 'INPE-PH-00774',
        'PAID', 'LIQUIDEE', NULL, 'LIQ-DEMO-005',
        120.00, 0.7000, 84.00, 36.00,
        'REAL', 'seed-corr-paid-005'
    )
ON CONFLICT DO NOTHING;

-- Cohérence V11 pour la FSE déjà payée (FSE-DEMO-PAID-005)
INSERT INTO processed_event (event_id, event_type, processed_at)
VALUES ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'paiement.ordonne', TIMESTAMPTZ '2026-11-25T10:00:00Z')
ON CONFLICT DO NOTHING;

INSERT INTO payment_trace (fse_id, payment_reference, status, montant, motif, event_id, processed_at)
VALUES (
    'FSE-DEMO-PAID-005',
    'PAY-DEMO-SEED-005',
    'PAID',
    84.00,
    NULL,
    'aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa',
    TIMESTAMPTZ '2026-11-25T10:00:00Z'
)
ON CONFLICT DO NOTHING;
