ALTER TABLE businesses ADD COLUMN storefront_enabled BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE customer_orders DROP FOREIGN KEY fk_customer_order_user;
ALTER TABLE customer_orders MODIFY created_by CHAR(36) NULL;
ALTER TABLE customer_orders ADD COLUMN storefront_token CHAR(36) NULL;
ALTER TABLE customer_orders ADD UNIQUE KEY uq_customer_order_storefront_token (storefront_token);
ALTER TABLE customer_orders ADD CONSTRAINT fk_customer_order_user FOREIGN KEY (created_by) REFERENCES app_users (id);
