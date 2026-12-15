ALTER TABLE stock_movements DROP CHECK chk_stock_movements_type;
ALTER TABLE stock_movements ADD CONSTRAINT chk_stock_movements_type
    CHECK (movement_type IN ('RECEIVE', 'ADJUSTMENT', 'SALE'));

CREATE TABLE sales (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    receipt_number VARCHAR(40) NOT NULL,
    subtotal DECIMAL(15,2) NOT NULL,
    discount_percent DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    discount_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    tax_rate DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    tax_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    total DECIMAL(15,2) NOT NULL,
    payment_method VARCHAR(20) NOT NULL,
    amount_tendered DECIMAL(15,2) NOT NULL,
    change_due DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    sold_by CHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_sales_business_id (business_id, id),
    UNIQUE KEY uq_sales_business_receipt (business_id, receipt_number),
    INDEX ix_sales_business_branch_date (business_id, branch_id, created_at),
    CONSTRAINT fk_sales_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE CASCADE,
    CONSTRAINT fk_sales_branch FOREIGN KEY (branch_id) REFERENCES business_branches (id),
    CONSTRAINT fk_sales_user FOREIGN KEY (sold_by) REFERENCES app_users (id),
    CONSTRAINT chk_sales_amounts CHECK (subtotal >= 0 AND discount_amount >= 0 AND tax_amount >= 0 AND total >= 0 AND amount_tendered >= total AND change_due >= 0),
    CONSTRAINT chk_sales_payment_method CHECK (payment_method = 'CASH')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sale_items (
    id CHAR(36) NOT NULL,
    sale_id CHAR(36) NOT NULL,
    business_id CHAR(36) NOT NULL,
    variant_id CHAR(36) NOT NULL,
    sku VARCHAR(80) NOT NULL,
    product_name VARCHAR(400) NOT NULL,
    quantity DECIMAL(15,3) NOT NULL,
    unit_price DECIMAL(15,2) NOT NULL,
    discount_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    tax_amount DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    line_total DECIMAL(15,2) NOT NULL,
    PRIMARY KEY (id),
    INDEX ix_sale_items_sale (sale_id),
    CONSTRAINT fk_sale_items_sale FOREIGN KEY (business_id, sale_id) REFERENCES sales (business_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_sale_items_variant FOREIGN KEY (business_id, variant_id)
        REFERENCES inventory_variants (business_id, id),
    CONSTRAINT chk_sale_items_values CHECK (quantity > 0 AND unit_price >= 0 AND discount_amount >= 0 AND tax_amount >= 0 AND line_total >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
