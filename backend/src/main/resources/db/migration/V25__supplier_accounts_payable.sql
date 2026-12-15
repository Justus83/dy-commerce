ALTER TABLE purchase_orders
    ADD COLUMN paid_total DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    ADD CONSTRAINT chk_purchase_paid_total CHECK (paid_total >= 0);

ALTER TABLE business_payments ADD COLUMN external_reference VARCHAR(120) NULL;
