ALTER TABLE stock_movements DROP CHECK chk_stock_movements_type;
ALTER TABLE stock_movements ADD CONSTRAINT chk_stock_movements_type
    CHECK (movement_type IN ('RECEIVE', 'ADJUSTMENT', 'SALE', 'RETURN'));

CREATE TABLE customers (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    name VARCHAR(160) NOT NULL,
    email VARCHAR(254) NULL,
    phone VARCHAR(40) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_customers_business (business_id, name),
    CONSTRAINT fk_customers_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE sales ADD COLUMN customer_id CHAR(36) NULL;
ALTER TABLE sales ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'COMPLETED';
ALTER TABLE sales ADD CONSTRAINT fk_sales_customer FOREIGN KEY (customer_id) REFERENCES customers (id);

CREATE TABLE purchase_orders (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    supplier_id CHAR(36) NOT NULL,
    order_number VARCHAR(40) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    total DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    created_by CHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    received_at TIMESTAMP(6) NULL,
    UNIQUE KEY uq_purchase_number (business_id, order_number),
    INDEX ix_purchase_orders_business (business_id, created_at),
    CONSTRAINT fk_purchase_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE CASCADE,
    CONSTRAINT fk_purchase_branch FOREIGN KEY (branch_id) REFERENCES business_branches (id),
    CONSTRAINT fk_purchase_supplier FOREIGN KEY (supplier_id) REFERENCES inventory_suppliers (id),
    CONSTRAINT fk_purchase_user FOREIGN KEY (created_by) REFERENCES app_users (id),
    CONSTRAINT chk_purchase_status CHECK (status IN ('DRAFT','RECEIVED','CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE purchase_order_items (
    id CHAR(36) NOT NULL PRIMARY KEY,
    purchase_order_id CHAR(36) NOT NULL,
    business_id CHAR(36) NOT NULL,
    variant_id CHAR(36) NOT NULL,
    quantity DECIMAL(15,3) NOT NULL,
    unit_cost DECIMAL(15,2) NOT NULL,
    CONSTRAINT fk_purchase_item_order FOREIGN KEY (purchase_order_id) REFERENCES purchase_orders (id) ON DELETE CASCADE,
    CONSTRAINT fk_purchase_item_variant FOREIGN KEY (business_id, variant_id) REFERENCES inventory_variants (business_id, id),
    CONSTRAINT chk_purchase_item CHECK (quantity > 0 AND unit_cost >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE customer_orders (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    customer_id CHAR(36) NOT NULL,
    order_number VARCHAR(40) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    total DECIMAL(15,2) NOT NULL,
    created_by CHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_customer_order_number (business_id, order_number),
    INDEX ix_customer_orders_business (business_id, created_at),
    CONSTRAINT fk_customer_order_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE CASCADE,
    CONSTRAINT fk_customer_order_branch FOREIGN KEY (branch_id) REFERENCES business_branches (id),
    CONSTRAINT fk_customer_order_customer FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT fk_customer_order_user FOREIGN KEY (created_by) REFERENCES app_users (id),
    CONSTRAINT chk_customer_order_status CHECK (status IN ('OPEN','CONFIRMED','PROCESSING','COMPLETED','CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE customer_order_items (
    id CHAR(36) NOT NULL PRIMARY KEY,
    order_id CHAR(36) NOT NULL,
    business_id CHAR(36) NOT NULL,
    variant_id CHAR(36) NOT NULL,
    quantity DECIMAL(15,3) NOT NULL,
    unit_price DECIMAL(15,2) NOT NULL,
    CONSTRAINT fk_customer_order_item_order FOREIGN KEY (order_id) REFERENCES customer_orders (id) ON DELETE CASCADE,
    CONSTRAINT fk_customer_order_item_variant FOREIGN KEY (business_id, variant_id) REFERENCES inventory_variants (business_id, id),
    CONSTRAINT chk_customer_order_item CHECK (quantity > 0 AND unit_price >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sale_returns (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    sale_id CHAR(36) NOT NULL,
    refund_total DECIMAL(15,2) NOT NULL,
    reason VARCHAR(300) NOT NULL,
    processed_by CHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_sale_return_sale FOREIGN KEY (business_id, sale_id) REFERENCES sales (business_id, id),
    CONSTRAINT fk_sale_return_branch FOREIGN KEY (branch_id) REFERENCES business_branches (id),
    CONSTRAINT fk_sale_return_user FOREIGN KEY (processed_by) REFERENCES app_users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sale_return_items (
    id CHAR(36) NOT NULL PRIMARY KEY,
    return_id CHAR(36) NOT NULL,
    sale_item_id CHAR(36) NOT NULL,
    variant_id CHAR(36) NOT NULL,
    quantity DECIMAL(15,3) NOT NULL,
    refund_amount DECIMAL(15,2) NOT NULL,
    CONSTRAINT fk_sale_return_item_return FOREIGN KEY (return_id) REFERENCES sale_returns (id) ON DELETE CASCADE,
    CONSTRAINT fk_sale_return_item_sale_item FOREIGN KEY (sale_item_id) REFERENCES sale_items (id),
    CONSTRAINT fk_sale_return_item_variant FOREIGN KEY (variant_id) REFERENCES inventory_variants (id),
    CONSTRAINT chk_sale_return_item CHECK (quantity > 0 AND refund_amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE business_payments (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    payment_type VARCHAR(20) NOT NULL,
    payment_method VARCHAR(20) NOT NULL DEFAULT 'CASH',
    amount DECIMAL(15,2) NOT NULL,
    reference_id CHAR(36) NOT NULL,
    recorded_by CHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_business_payments_history (business_id, created_at),
    CONSTRAINT fk_business_payment_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE CASCADE,
    CONSTRAINT fk_business_payment_branch FOREIGN KEY (branch_id) REFERENCES business_branches (id),
    CONSTRAINT fk_business_payment_user FOREIGN KEY (recorded_by) REFERENCES app_users (id),
    CONSTRAINT chk_business_payment_type CHECK (payment_type IN ('SALE','PURCHASE','REFUND','ORDER')),
    CONSTRAINT chk_business_payment_amount CHECK (amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
