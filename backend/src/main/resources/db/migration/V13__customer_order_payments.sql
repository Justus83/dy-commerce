ALTER TABLE customer_orders
    ADD COLUMN paid_total DECIMAL(15,2) NOT NULL DEFAULT 0.00;

UPDATE customer_orders SET paid_total=total WHERE status='COMPLETED';

ALTER TABLE customer_orders
    ADD CONSTRAINT chk_customer_order_paid CHECK (paid_total >= 0 AND paid_total <= total);
