ALTER TABLE inventory_variants
    ADD COLUMN scale_barcode_mode VARCHAR(12) NOT NULL DEFAULT 'WEIGHT',
    ADD CONSTRAINT chk_scale_barcode_mode CHECK (scale_barcode_mode IN ('WEIGHT','PRICE'));
