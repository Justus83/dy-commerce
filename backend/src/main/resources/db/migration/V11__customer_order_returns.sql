ALTER TABLE customer_orders DROP CHECK chk_customer_order_status;
ALTER TABLE customer_orders ADD CONSTRAINT chk_customer_order_status
    CHECK (status IN ('OPEN','CONFIRMED','PROCESSING','COMPLETED','CANCELLED','PARTIALLY_RETURNED','RETURNED'));

CREATE TABLE customer_order_returns (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    order_id CHAR(36) NOT NULL,
    refund_total DECIMAL(15,2) NOT NULL,
    reason VARCHAR(300) NOT NULL,
    processed_by CHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_order_returns_order (business_id, order_id, created_at),
    CONSTRAINT fk_order_return_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE CASCADE,
    CONSTRAINT fk_order_return_branch FOREIGN KEY (branch_id) REFERENCES business_branches (id),
    CONSTRAINT fk_order_return_order FOREIGN KEY (order_id) REFERENCES customer_orders (id),
    CONSTRAINT fk_order_return_user FOREIGN KEY (processed_by) REFERENCES app_users (id),
    CONSTRAINT chk_order_return_amount CHECK (refund_total >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE customer_order_return_items (
    id CHAR(36) NOT NULL PRIMARY KEY,
    return_id CHAR(36) NOT NULL,
    order_item_id CHAR(36) NOT NULL,
    variant_id CHAR(36) NOT NULL,
    quantity DECIMAL(15,3) NOT NULL,
    refund_amount DECIMAL(15,2) NOT NULL,
    CONSTRAINT fk_order_return_item_return FOREIGN KEY (return_id) REFERENCES customer_order_returns (id) ON DELETE CASCADE,
    CONSTRAINT fk_order_return_item_order_item FOREIGN KEY (order_item_id) REFERENCES customer_order_items (id),
    CONSTRAINT fk_order_return_item_variant FOREIGN KEY (variant_id) REFERENCES inventory_variants (id),
    CONSTRAINT chk_order_return_item_values CHECK (quantity > 0 AND refund_amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
