-- Les anciennes références restent sans tarif tant que la correspondance G1 n'est pas connue.
ALTER TABLE medication_catalog
    ADD COLUMN g1_product_code VARCHAR(32),
    ADD COLUMN unit_price_mad NUMERIC(12, 2),
    ADD CONSTRAINT medication_g1_price_pair CHECK (
        (g1_product_code IS NULL AND unit_price_mad IS NULL)
        OR (g1_product_code IS NOT NULL AND btrim(g1_product_code) <> ''
            AND unit_price_mad IS NOT NULL AND unit_price_mad BETWEEN 0 AND 9999999999.99)
    );
