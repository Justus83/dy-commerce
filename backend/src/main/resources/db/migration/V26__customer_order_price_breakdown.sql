ALTER TABLE customer_orders
    ADD COLUMN subtotal DECIMAL(15,2) NOT NULL DEFAULT 0,
    ADD COLUMN discount_amount DECIMAL(15,2) NOT NULL DEFAULT 0,
    ADD COLUMN tax_rate DECIMAL(7,4) NOT NULL DEFAULT 0,
    ADD COLUMN tax_amount DECIMAL(15,2) NOT NULL DEFAULT 0,
    ADD COLUMN shipping_fee DECIMAL(15,2) NOT NULL DEFAULT 0;

UPDATE customer_orders SET subtotal=total;

ALTER TABLE customer_order_items
    ADD COLUMN line_total DECIMAL(15,2) NOT NULL DEFAULT 0;

UPDATE customer_order_items SET line_total=ROUND(quantity*unit_price,2);
