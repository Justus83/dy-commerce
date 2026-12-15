CREATE TABLE storefront_delivery_settings (
    business_id CHAR(36) NOT NULL PRIMARY KEY,
    pickup_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    delivery_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    delivery_fee DECIMAL(15,2) NOT NULL DEFAULT 0,
    delivery_instructions VARCHAR(500) NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_storefront_delivery_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT chk_storefront_delivery_fee CHECK (delivery_fee >= 0),
    CONSTRAINT chk_storefront_fulfillment_option CHECK (pickup_enabled=TRUE OR delivery_enabled=TRUE)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE customer_orders
    ADD COLUMN delivery_method VARCHAR(16) NOT NULL DEFAULT 'PICKUP',
    ADD COLUMN delivery_address VARCHAR(500) NULL;
