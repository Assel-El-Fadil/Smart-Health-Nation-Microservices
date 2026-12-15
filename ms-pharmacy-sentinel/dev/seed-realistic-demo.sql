-- Local PostgreSQL only. Public directory facts and synthetic activity use disjoint office codes.
\set ON_ERROR_STOP on

BEGIN;
SET LOCAL TIME ZONE 'Africa/Casablanca';

DO $$
BEGIN
    IF current_database() <> 'pharmacy'
        OR inet_server_port() IS DISTINCT FROM 5434
        OR inet_server_addr() IS DISTINCT FROM '127.0.0.1'::inet THEN
        RAISE EXCEPTION 'Expected the local pharmacy database at 127.0.0.1:5434';
    END IF;
END $$;

SET LOCAL pharmacy.registry_actor = 'import-annuaire-public';

CREATE TEMP TABLE realistic_demo_official_office (
    province TEXT NOT NULL,
    city TEXT NOT NULL,
    name TEXT NOT NULL,
    PRIMARY KEY (province, name)
) ON COMMIT DROP;

\ir seed-ammps-offices.sql

INSERT INTO pharmacy_office (code, name, address, province_code, region_code, commune_code, sector)
SELECT 'REF-AMMPS-' || t.province_code || '-' || upper(substr(md5(o.name), 1, 16)),
       o.name, initcap(o.city) || ' - adresse non publiee', t.province_code, t.region_code,
       o.city, 'PRIVATE'
FROM realistic_demo_official_office o
JOIN pharmacy_territory t ON t.province_code = o.province
WHERE NOT EXISTS (
    SELECT 1 FROM pharmacy_office existing
    WHERE existing.province_code = o.province AND existing.sector = 'PRIVATE'
      AND lower(existing.name) = lower(o.name)
)
ON CONFLICT (code) DO NOTHING;

-- Public pharmacy services documented by the hospitals or their public administration.
-- https://chumarrakech.ma/index.php/le-chu/services-hospitaliers
-- https://chuibnrochd.ma/?nos_hopitaux=cctd
-- https://www.gst-fm.ma/documents/organisation-administrative.pdf (art. 153)
INSERT INTO pharmacy_office (code, name, address, province_code, region_code, commune_code, sector)
SELECT ref.code, ref.name, ref.address, t.province_code, t.region_code, ref.city, 'PUBLIC'
FROM (VALUES
    ('REF-PUB-MAR-ARRAZI', 'Pharmacie centrale - Hopital Arrazi, CHU Mohammed VI',
     'Hopital Arrazi, Marrakech', 'MAR', 'MARRAKECH'),
    ('REF-PUB-MAR-TOFAIL', 'Pharmacie - Hopital Ibn Tofail, CHU Mohammed VI',
     'Hopital Ibn Tofail, Marrakech', 'MAR', 'MARRAKECH'),
    ('REF-PUB-CAS-CCTD', 'Pharmacie hospitaliere - CCTD, CHU Ibn Rochd',
     '8, rue Lahcen El Arjoun, Casablanca', 'CAS', 'CASABLANCA'),
    ('REF-PUB-FES-HASSAN2', 'Pharmacie hospitaliere - Hopital universitaire des specialites Hassan II',
     'Hopital universitaire des specialites Hassan II, Fes', 'FES', 'FES')
) AS ref(code, name, address, province, city)
JOIN pharmacy_territory t ON t.province_code = ref.province
ON CONFLICT (code) DO NOTHING;

SET LOCAL pharmacy.registry_actor = 'demo-local';

CREATE TEMP TABLE realistic_demo_site ON COMMIT DROP AS
SELECT 'DEMO-BASE-' || t.province_code || '-' || lpad(n::text, 2, '0') AS code,
       t.province_code, t.region_code, place.city,
       place.lat + (n - 4) * 0.0014 AS latitude,
       place.lng + (n - 4) * 0.0017 AS longitude,
       n AS slot, place.region_index
FROM (VALUES
    ('CAS', 'CASABLANCA', 33.5731, -7.5898, 0),
    ('FES', 'FES', 34.0331, -4.9995, 1),
    ('MAR', 'MARRAKECH', 31.6295, -7.9811, 2),
    ('RAB', 'RABAT', 34.0209, -6.8416, 3),
    ('TNG', 'TANGER', 35.7595, -5.8340, 4),
    ('TET', 'TETOUAN', 35.5785, -5.3684, 5)
) AS place(province, city, lat, lng, region_index)
JOIN pharmacy_territory t ON t.province_code = place.province
CROSS JOIN generate_series(1, 7) AS slots(n);

INSERT INTO pharmacy_office
    (code, name, address, province_code, region_code, commune_code, latitude, longitude, sector, active)
SELECT code,
       CASE WHEN slot IN (6, 7) THEN 'Pharmacie hospitaliere demo '
            ELSE 'Officine demo ' END || initcap(city) || ' ' || slot,
       'Site fictif, ' || initcap(city), province_code, region_code, city, latitude, longitude,
       CASE WHEN slot IN (6, 7) THEN 'PUBLIC' ELSE 'PRIVATE' END,
       NOT (slot = 5 AND region_index IN (1, 4))
FROM realistic_demo_site
ON CONFLICT (code) DO NOTHING;

-- Generic substance names and test presentations. Prescription flags are demo values.
CREATE TEMP TABLE realistic_demo_product ON COMMIT DROP AS
SELECT n, md5('demo-base:med:' || n)::uuid AS id, 'BASE-M' || lpad(n::text, 3, '0') AS code,
       dci, strength, form, unit, category, rx
FROM (VALUES
    (1, 'Paracetamol', '500 mg', 'Comprime', 'Boite', 'Antalgique', false),
    (2, 'Paracetamol', '1 g', 'Comprime', 'Boite', 'Antalgique', false),
    (3, 'Ibuprofene', '200 mg', 'Comprime', 'Boite', 'Anti-inflammatoire', false),
    (4, 'Amoxicilline', '500 mg', 'Gelule', 'Boite', 'Antibiotique', true),
    (5, 'Amoxicilline / acide clavulanique', '1 g / 125 mg', 'Sachet', 'Boite', 'Antibiotique', true),
    (6, 'Azithromycine', '500 mg', 'Comprime', 'Boite', 'Antibiotique', true),
    (7, 'Cefixime', '200 mg', 'Comprime', 'Boite', 'Antibiotique', true),
    (8, 'Metformine', '500 mg', 'Comprime', 'Boite', 'Antidiabetique', true),
    (9, 'Metformine', '850 mg', 'Comprime', 'Boite', 'Antidiabetique', true),
    (10, 'Gliclazide', '30 mg', 'Comprime', 'Boite', 'Antidiabetique', true),
    (11, 'Amlodipine', '5 mg', 'Comprime', 'Boite', 'Antihypertenseur', true),
    (12, 'Losartan', '50 mg', 'Comprime', 'Boite', 'Antihypertenseur', true),
    (13, 'Enalapril', '10 mg', 'Comprime', 'Boite', 'Antihypertenseur', true),
    (14, 'Atorvastatine', '20 mg', 'Comprime', 'Boite', 'Hypolipemiant', true),
    (15, 'Rosuvastatine', '10 mg', 'Comprime', 'Boite', 'Hypolipemiant', true),
    (16, 'Omeprazole', '20 mg', 'Gelule', 'Boite', 'Gastroenterologie', true),
    (17, 'Pantoprazole', '40 mg', 'Comprime', 'Boite', 'Gastroenterologie', true),
    (18, 'Phloroglucinol', '80 mg', 'Comprime', 'Boite', 'Antispasmodique', false),
    (19, 'Loratadine', '10 mg', 'Comprime', 'Boite', 'Antihistaminique', false),
    (20, 'Cetirizine', '10 mg', 'Comprime', 'Boite', 'Antihistaminique', false),
    (21, 'Salbutamol', '100 mcg/dose', 'Inhalateur', 'Flacon', 'Bronchodilatateur', true),
    (22, 'Budesonide', '200 mcg/dose', 'Inhalateur', 'Flacon', 'Pneumologie', true),
    (23, 'Furosemide', '40 mg', 'Comprime', 'Boite', 'Diuretique', true),
    (24, 'Spironolactone', '25 mg', 'Comprime', 'Boite', 'Diuretique', true),
    (25, 'Levothyroxine', '50 mcg', 'Comprime', 'Boite', 'Endocrinologie', true),
    (26, 'Fer', '80 mg', 'Comprime', 'Boite', 'Supplementation', false),
    (27, 'Acide folique', '5 mg', 'Comprime', 'Boite', 'Supplementation', false),
    (28, 'Cholecalciferol', '1000 UI', 'Solution buvable', 'Flacon', 'Supplementation', false),
    (29, 'Hydrocortisone', '1 %', 'Creme', 'Tube', 'Dermatologie', true),
    (30, 'Clotrimazole', '1 %', 'Creme', 'Tube', 'Dermatologie', false),
    (31, 'Acetylcysteine', '200 mg', 'Sachet', 'Boite', 'Pneumologie', false),
    (32, 'Chlorhexidine', '0,12 %', 'Bain de bouche', 'Flacon', 'Antiseptique', false)
) AS item(n, dci, strength, form, unit, category, rx);

INSERT INTO medication_catalog
    (id, system, code, international_nonproprietary_name, brand_name, strength,
     pharmaceutical_form, dispensing_unit, product_class, ordonnance_requise, active)
SELECT id, 'DEMO', code, dci, dci || ' Demo', strength, form, unit, category, rx, n <= 30
FROM realistic_demo_product
ON CONFLICT (system, code) DO NOTHING;

CREATE TEMP TABLE realistic_demo_stock ON COMMIT DROP AS
SELECT s.code AS office_code, p.id AS medication_id, p.code AS medication_code,
       'demo-local'::text AS actor,
       CASE WHEN (p.n + s.slot + s.region_index) % 13 = 0 THEN 0
            WHEN (p.n + s.slot) % 11 = 0 THEN 3
            ELSE 12 + ((p.n * 19 + s.slot * 7 + s.region_index * 13) % 93) END AS quantity,
       now() - make_interval(days => (p.n + s.slot) % 5, hours => 2 + p.n % 10) AS changed_at,
       p.n
FROM realistic_demo_site s
JOIN pharmacy_office o ON o.code = s.code AND o.active
CROSS JOIN realistic_demo_product p
WHERE p.n <= 30 AND (p.n + s.slot) % 7 <> 0;

CREATE TEMP TABLE realistic_demo_stock_added (LIKE realistic_demo_stock) ON COMMIT DROP;

WITH inserted AS (
    INSERT INTO pharmacy_inventory (pharmacy_code, medication_id, quantity, updated_at, reorder_threshold)
    SELECT office_code, medication_id, quantity, changed_at, 7 FROM realistic_demo_stock
    ON CONFLICT (pharmacy_code, medication_id) DO NOTHING
    RETURNING pharmacy_code, medication_id
)
INSERT INTO realistic_demo_stock_added
SELECT stock.* FROM realistic_demo_stock stock
JOIN inserted i ON i.pharmacy_code = stock.office_code AND i.medication_id = stock.medication_id;

INSERT INTO pharmacy_inventory_debit (dispensation_id, pharmacy_code, request_lines)
SELECT md5('demo-base:debit:' || office_code || ':' || medication_code)::uuid, office_code,
       medication_id::text || ':2'
FROM realistic_demo_stock_added WHERE n % 3 = 0
ON CONFLICT (dispensation_id) DO NOTHING;

INSERT INTO pharmacy_inventory_movement
    (pharmacy_code, medication_id, kind, previous_quantity, new_quantity, reason, actor_uid,
     occurred_at, dispensation_id)
SELECT s.office_code, s.medication_id, m.kind, m.previous_quantity, m.new_quantity, m.reason, s.actor,
       s.changed_at - m.age, m.debit_id
FROM realistic_demo_stock_added s
CROSS JOIN LATERAL (VALUES
    ('INITIAL', NULL::integer, s.quantity + 15, 'Inventaire initial', interval '42 days', NULL::uuid),
    ('RESTOCK', s.quantity + 15, s.quantity + 25, 'Reception fournisseur', interval '14 days', NULL::uuid),
    ('CORRECTION', s.quantity + 25, s.quantity + CASE WHEN s.n % 3 = 0 THEN 2 ELSE 0 END,
     'Comptage physique', CASE WHEN s.n % 3 = 0 THEN interval '2 days' ELSE interval '0 days' END, NULL::uuid),
    ('DISPENSATION', s.quantity + 2, s.quantity, 'Delivrance simulee', interval '0 days',
     md5('demo-base:debit:' || s.office_code || ':' || s.medication_code)::uuid)
) AS m(kind, previous_quantity, new_quantity, reason, age, debit_id)
WHERE m.kind <> 'DISPENSATION' OR s.n % 3 = 0
ORDER BY s.office_code, s.medication_id, m.age DESC;

WITH new_report AS (
    INSERT INTO shortage_report
        (id, pharmacy_code, medication_system, medication_code, availability, status, source,
         reporter_uid, reported_at, resolved_by_uid, resolved_at)
    SELECT md5('demo-base:shortage:' || s.office_code || ':' || s.medication_code)::uuid,
           s.office_code, 'DEMO', s.medication_code,
           CASE WHEN i.quantity = 0 OR i.quantity > 7 THEN 'OUT_OF_STOCK' ELSE 'LOW_STOCK' END,
           CASE WHEN i.quantity <= 7 THEN 'REPORTED' ELSE 'RESOLVED' END,
           CASE WHEN s.n % 3 = 0 THEN 'DECLARED' ELSE 'AUTOMATIC' END,
           s.actor, CASE WHEN i.quantity <= 7 THEN i.updated_at ELSE i.updated_at - interval '17 days' END,
           CASE WHEN i.quantity > 7 THEN s.actor END,
           CASE WHEN i.quantity > 7 THEN i.updated_at - interval '14 days' END
    FROM realistic_demo_stock s
    JOIN pharmacy_inventory i ON i.pharmacy_code = s.office_code AND i.medication_id = s.medication_id
    WHERE (i.quantity <= 7 OR s.n % 9 = 0)
      AND NOT EXISTS (
          SELECT 1 FROM shortage_report r
          WHERE r.pharmacy_code = s.office_code AND r.medication_system = 'DEMO'
            AND r.medication_code = s.medication_code
      )
    ON CONFLICT DO NOTHING
    RETURNING id, reporter_uid, reported_at, resolved_by_uid, resolved_at
)
INSERT INTO shortage_report_event (report_id, event_type, actor_uid, occurred_at)
SELECT id, 'REPORTED', reporter_uid, reported_at FROM new_report
UNION ALL
SELECT id, 'RESOLVED', resolved_by_uid, resolved_at FROM new_report WHERE resolved_at IS NOT NULL;

INSERT INTO pharmacovigilance_report
    (id, pharmacy_code, reporter_uid, medication_system, medication_code, suspected_product_name,
     reaction_onset_date, reaction_description, reporter_assessed_severity, reporter_reported_outcome,
     status, reported_at)
SELECT md5('demo-base:vigilance:' || site.code || ':' || p.code)::uuid, site.code,
       'demo-local', 'DEMO', p.code, p.dci || ' Demo', CURRENT_DATE - (p.n + site.slot + 1),
       'Cas fictif de demonstration, sans donnees personnelles.',
       CASE WHEN p.n = 6 THEN 'SERIOUS' ELSE 'NON_SERIOUS' END,
       CASE WHEN p.n = 6 THEN 'RECOVERING' ELSE 'RECOVERED' END,
       'LOCAL_RECORDED', CURRENT_DATE - (p.n + site.slot) + interval '11 hours'
FROM realistic_demo_site site
CROSS JOIN realistic_demo_product p
WHERE site.slot IN (1, 6) AND p.n IN (4, 6)
ON CONFLICT (id) DO NOTHING;

INSERT INTO sentinel_enrollment (id, pharmacy_code, enrolled_at, enrolled_by)
SELECT md5('demo-base:enrollment:' || o.code)::uuid, o.code, now() - interval '120 days', 'demo-local'
FROM realistic_demo_site s JOIN pharmacy_office o ON o.code = s.code AND o.active
WHERE s.slot IN (1, 2, 3, 4, 6)
ON CONFLICT DO NOTHING;

WITH batch AS (
    SELECT md5('demo-base:sales:' || s.code || ':' || d.sales_date)::uuid AS id,
           s.code, d.sales_date, s.slot, s.region_index
    FROM realistic_demo_site s
    JOIN sentinel_enrollment e ON e.pharmacy_code = s.code AND e.ended_at IS NULL
    CROSS JOIN generate_series(1, 60) AS days(ago)
    CROSS JOIN LATERAL (SELECT CURRENT_DATE - ago AS sales_date) d
    WHERE (ago + s.slot + s.region_index) % 5 <> 0
), detail AS (
    SELECT b.id AS batch_id, p.id AS medication_id,
           1 + ((extract(doy FROM b.sales_date)::integer + p.n * 11 + b.slot + b.region_index) % 24) AS quantity
    FROM batch b CROSS JOIN realistic_demo_product p
    WHERE p.n <= 30 AND (extract(doy FROM b.sales_date)::integer + p.n + b.slot) % 4 = 0
), totals AS (
    SELECT batch_id, count(*) AS line_count, sum(quantity) AS quantity FROM detail GROUP BY batch_id
), inserted AS (
    INSERT INTO sales_ingestion_batch
        (id, pharmacy_code, sales_date, source, payload_checksum, record_count, total_quantity,
         status, submitted_by_uid, received_at)
    SELECT b.id, b.code, b.sales_date, CASE WHEN b.slot % 2 = 0 THEN 'API' ELSE 'CSV' END,
           encode(sha256(convert_to(b.id::text, 'UTF8')), 'hex'), t.line_count, t.quantity,
           'ACCEPTED', 'demo-local',
           (b.sales_date + 1) + interval '7 hours'
    FROM batch b JOIN totals t ON t.batch_id = b.id
    ON CONFLICT DO NOTHING
    RETURNING id
)
INSERT INTO sales_line (batch_id, medication_id, quantity)
SELECT detail.batch_id, detail.medication_id, detail.quantity
FROM detail JOIN inserted ON inserted.id = detail.batch_id;

INSERT INTO sales_ingestion_batch
    (id, pharmacy_code, sales_date, source, payload_checksum, record_count, total_quantity,
     status, submitted_by_uid, received_at, rejection_reason)
SELECT md5('demo-base:rejected:' || code)::uuid, code, CURRENT_DATE - 3, 'CSV',
       encode(sha256(convert_to('demo-base:rejected:' || code, 'UTF8')), 'hex'), 0, 0,
       'REJECTED', 'demo-local', now() - interval '2 days', 'Reference medicament absente du fichier de test'
FROM realistic_demo_site WHERE slot IN (2, 6)
ON CONFLICT DO NOTHING;

WITH groups AS (
    SELECT o.region_code, r.medication_system || '|' || r.medication_code AS subject, count(*) AS observed
    FROM shortage_report r
    JOIN realistic_demo_site s ON s.code = r.pharmacy_code
    JOIN pharmacy_office o ON o.code = s.code
    WHERE r.status = 'REPORTED'
    GROUP BY o.region_code, r.medication_system, r.medication_code
    HAVING count(*) >= 2
), numbered AS (
    SELECT *, row_number() OVER (ORDER BY region_code, subject) AS n FROM groups
)
INSERT INTO sanitary_signal
    (id, signal_type, region_code, subject, period_start, period_end, observed_value,
     expected_value, score, status, detected_at, reviewed_by_uid, reviewed_at, review_note)
SELECT md5('demo-base:signal:' || region_code || ':' || subject)::uuid,
       'SHORTAGE_CLUSTER', region_code, subject, CURRENT_DATE - 7, CURRENT_DATE,
       observed, 1, observed - 1, CASE WHEN n % 4 = 0 THEN 'DISMISSED' ELSE 'NEW' END,
       now() - interval '1 hour', CASE WHEN n % 4 = 0 THEN 'demo-local' END,
       CASE WHEN n % 4 = 0 THEN now() END,
       CASE WHEN n % 4 = 0 THEN 'Exercice de demonstration' END
FROM numbered
ON CONFLICT DO NOTHING;

COMMIT;
