ALTER TABLE purchase_orders DROP CHECK chk_purchase_status;
ALTER TABLE purchase_orders ADD CONSTRAINT chk_purchase_status
    CHECK (status IN ('DRAFT','PARTIALLY_RECEIVED','RECEIVED','CANCELLED'));

ALTER TABLE purchase_order_items
    ADD COLUMN received_quantity DECIMAL(15,3) NOT NULL DEFAULT 0.000;
