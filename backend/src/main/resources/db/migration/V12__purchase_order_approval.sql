ALTER TABLE purchase_orders DROP CHECK chk_purchase_status;
ALTER TABLE purchase_orders ADD CONSTRAINT chk_purchase_status
    CHECK (status IN ('DRAFT','APPROVED','PARTIALLY_RECEIVED','RECEIVED','CANCELLED'));
