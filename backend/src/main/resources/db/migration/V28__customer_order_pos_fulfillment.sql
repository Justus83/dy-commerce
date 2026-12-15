ALTER TABLE customer_orders
    ADD COLUMN discount_percent DECIMAL(5,2) NOT NULL DEFAULT 0.00;

UPDATE customer_orders SET discount_percent=ROUND(discount_amount*100/NULLIF(subtotal,0),2) WHERE subtotal>0 AND discount_amount>0;

ALTER TABLE customer_order_items
    ADD COLUMN discount_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    ADD COLUMN tax_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00;

UPDATE customer_order_items oi
JOIN customer_orders o ON o.id=oi.order_id AND o.business_id=oi.business_id
SET oi.discount_amount=ROUND(oi.quantity*oi.unit_price*o.discount_percent/100,2),
    oi.tax_amount=oi.line_total-ROUND(oi.quantity*oi.unit_price,2)+ROUND(oi.quantity*oi.unit_price*o.discount_percent/100,2);

ALTER TABLE sales
    ADD COLUMN shipping_fee DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    ADD COLUMN customer_order_id CHAR(36) NULL,
    ADD UNIQUE KEY uq_sales_customer_order (customer_order_id),
    ADD CONSTRAINT fk_sales_customer_order FOREIGN KEY (customer_order_id) REFERENCES customer_orders(id);

ALTER TABLE sales DROP CHECK chk_sales_payment_method;
ALTER TABLE sales ADD CONSTRAINT chk_sales_payment_method CHECK (payment_method IN ('CASH','ORDER'));

ALTER TABLE stock_movements DROP CHECK chk_stock_movements_type;
ALTER TABLE stock_movements ADD CONSTRAINT chk_stock_movements_type
    CHECK (movement_type IN ('RECEIVE','ADJUSTMENT','SALE','RETURN','ONLINE_ORDER','ONLINE_CANCEL','TABLE_RESERVE','TABLE_RELEASE','TABLE_SETTLED','WARRANTY_REPLACEMENT','SUPPLIER_RETURN','ORDER_FULFILLMENT'));
