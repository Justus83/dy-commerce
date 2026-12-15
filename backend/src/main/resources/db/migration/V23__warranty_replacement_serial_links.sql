ALTER TABLE inventory_serials
    ADD COLUMN replaced_for_serial_id CHAR(36) NULL,
    ADD UNIQUE KEY uq_inventory_serial_replacement (replaced_for_serial_id),
    ADD CONSTRAINT fk_inventory_serial_replaced_for FOREIGN KEY (replaced_for_serial_id) REFERENCES inventory_serials(id);

ALTER TABLE warranty_claims
    ADD COLUMN replacement_serial_id CHAR(36) NULL,
    ADD UNIQUE KEY uq_warranty_claim_replacement_serial (replacement_serial_id),
    ADD CONSTRAINT fk_warranty_claim_replacement_serial FOREIGN KEY (replacement_serial_id) REFERENCES inventory_serials(id);

ALTER TABLE stock_movements DROP CHECK chk_stock_movements_type;
ALTER TABLE stock_movements ADD CONSTRAINT chk_stock_movements_type
    CHECK (movement_type IN ('RECEIVE','ADJUSTMENT','SALE','RETURN','ONLINE_ORDER','ONLINE_CANCEL','TABLE_RESERVE','TABLE_RELEASE','TABLE_SETTLED','WARRANTY_REPLACEMENT'));
