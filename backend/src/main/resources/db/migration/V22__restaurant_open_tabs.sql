ALTER TABLE stock_movements DROP CHECK chk_stock_movements_type;
ALTER TABLE stock_movements ADD CONSTRAINT chk_stock_movements_type
    CHECK (movement_type IN ('RECEIVE','ADJUSTMENT','SALE','RETURN','ONLINE_ORDER','ONLINE_CANCEL','TABLE_RESERVE','TABLE_RELEASE','TABLE_SETTLED'));

CREATE TABLE restaurant_tabs (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    table_id CHAR(36) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN',
    opened_by CHAR(36) NOT NULL,
    closed_sale_id CHAR(36) NULL,
    open_table_id CHAR(36) GENERATED ALWAYS AS (CASE WHEN status='OPEN' THEN table_id ELSE NULL END) STORED,
    opened_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    closed_at TIMESTAMP(6) NULL,
    UNIQUE KEY uq_restaurant_open_table (business_id,branch_id,open_table_id),
    INDEX ix_restaurant_tab_branch_status (business_id,branch_id,status,opened_at),
    CONSTRAINT fk_restaurant_tab_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_restaurant_tab_branch FOREIGN KEY (branch_id) REFERENCES business_branches(id),
    CONSTRAINT fk_restaurant_tab_table FOREIGN KEY (table_id) REFERENCES restaurant_tables(id),
    CONSTRAINT fk_restaurant_tab_user FOREIGN KEY (opened_by) REFERENCES app_users(id),
    CONSTRAINT fk_restaurant_tab_sale FOREIGN KEY (closed_sale_id) REFERENCES sales(id),
    CONSTRAINT chk_restaurant_tab_status CHECK (status IN ('OPEN','PAID','CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE restaurant_tab_items (
    id CHAR(36) NOT NULL PRIMARY KEY,
    tab_id CHAR(36) NOT NULL,
    variant_id CHAR(36) NOT NULL,
    product_name VARCHAR(400) NOT NULL,
    sku VARCHAR(80) NOT NULL,
    quantity DECIMAL(15,3) NOT NULL,
    unit_price DECIMAL(15,2) NOT NULL,
    kitchen_note VARCHAR(300) NULL,
    sent_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_restaurant_tab_items (tab_id,created_at),
    CONSTRAINT fk_restaurant_tab_item_tab FOREIGN KEY (tab_id) REFERENCES restaurant_tabs(id) ON DELETE CASCADE,
    CONSTRAINT fk_restaurant_tab_item_variant FOREIGN KEY (variant_id) REFERENCES inventory_variants(id),
    CONSTRAINT chk_restaurant_tab_item CHECK (quantity > 0 AND unit_price >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE restaurant_tab_kitchen_tickets (
    id CHAR(36) NOT NULL PRIMARY KEY,
    tab_id CHAR(36) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    INDEX ix_restaurant_tab_kitchen (tab_id,status,created_at),
    CONSTRAINT fk_restaurant_tab_kitchen_tab FOREIGN KEY (tab_id) REFERENCES restaurant_tabs(id) ON DELETE CASCADE,
    CONSTRAINT chk_restaurant_tab_kitchen_status CHECK (status IN ('PENDING','PREPARING','READY','SERVED','CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE restaurant_tab_kitchen_items (
    id CHAR(36) NOT NULL PRIMARY KEY,
    ticket_id CHAR(36) NOT NULL,
    product_name VARCHAR(400) NOT NULL,
    sku VARCHAR(80) NOT NULL,
    quantity DECIMAL(15,3) NOT NULL,
    kitchen_note VARCHAR(300) NULL,
    CONSTRAINT fk_restaurant_tab_kitchen_item_ticket FOREIGN KEY (ticket_id) REFERENCES restaurant_tab_kitchen_tickets(id) ON DELETE CASCADE,
    CONSTRAINT chk_restaurant_tab_kitchen_item_quantity CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
