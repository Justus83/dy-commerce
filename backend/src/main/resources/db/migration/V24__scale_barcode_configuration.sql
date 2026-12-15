ALTER TABLE inventory_variants
    ADD COLUMN scale_barcode_prefix CHAR(2) NULL,
    ADD COLUMN scale_plu CHAR(5) NULL,
    ADD UNIQUE KEY uq_inventory_variant_scale_plu (business_id,scale_barcode_prefix,scale_plu);
