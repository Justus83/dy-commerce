ALTER TABLE inventory_variants
    ADD COLUMN color VARCHAR(60) NOT NULL DEFAULT '',
    ADD COLUMN size_label VARCHAR(60) NOT NULL DEFAULT '',
    ADD COLUMN unit_of_measure VARCHAR(24) NOT NULL DEFAULT 'each',
    ADD COLUMN batch_tracked BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN serial_tracked BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN warranty_months INT NOT NULL DEFAULT 0;

CREATE TABLE inventory_batches (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    variant_id CHAR(36) NOT NULL,
    supplier_id CHAR(36) NULL,
    batch_number VARCHAR(100) NOT NULL,
    expiry_date DATE NOT NULL,
    quantity DECIMAL(15,3) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_inventory_batch (business_id, branch_id, variant_id, batch_number),
    INDEX ix_inventory_batch_expiry (business_id, branch_id, variant_id, expiry_date),
    CONSTRAINT fk_inventory_batch_variant FOREIGN KEY (business_id, variant_id)
        REFERENCES inventory_variants (business_id, id),
    CONSTRAINT fk_inventory_batch_branch FOREIGN KEY (branch_id) REFERENCES business_branches (id),
    CONSTRAINT fk_inventory_batch_supplier FOREIGN KEY (supplier_id) REFERENCES inventory_suppliers (id) ON DELETE SET NULL,
    CONSTRAINT chk_inventory_batch_quantity CHECK (quantity >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE inventory_serials (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    variant_id CHAR(36) NOT NULL,
    serial_number VARCHAR(120) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'IN_STOCK',
    warranty_months INT NOT NULL DEFAULT 0,
    warranty_expires DATE NULL,
    sale_id CHAR(36) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_inventory_serial_business (business_id, serial_number),
    INDEX ix_inventory_serial_stock (business_id, branch_id, variant_id, status),
    CONSTRAINT fk_inventory_serial_variant FOREIGN KEY (business_id, variant_id)
        REFERENCES inventory_variants (business_id, id),
    CONSTRAINT fk_inventory_serial_branch FOREIGN KEY (branch_id) REFERENCES business_branches (id),
    CONSTRAINT fk_inventory_serial_sale FOREIGN KEY (sale_id) REFERENCES sales (id),
    CONSTRAINT chk_inventory_serial_status CHECK (status IN ('IN_STOCK', 'SOLD', 'RETURNED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE restaurant_tables (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    table_name VARCHAR(60) NOT NULL,
    seats INT NOT NULL DEFAULT 2,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_restaurant_table (business_id, branch_id, table_name),
    CONSTRAINT fk_restaurant_table_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE CASCADE,
    CONSTRAINT fk_restaurant_table_branch FOREIGN KEY (branch_id) REFERENCES business_branches (id),
    CONSTRAINT chk_restaurant_table_seats CHECK (seats > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE sales ADD COLUMN table_id CHAR(36) NULL;
ALTER TABLE sales ADD CONSTRAINT fk_sales_restaurant_table FOREIGN KEY (table_id) REFERENCES restaurant_tables (id);

CREATE TABLE kitchen_tickets (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    sale_id CHAR(36) NOT NULL,
    table_id CHAR(36) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_kitchen_ticket_sale (sale_id),
    INDEX ix_kitchen_ticket_queue (business_id, branch_id, status, created_at),
    CONSTRAINT fk_kitchen_ticket_business FOREIGN KEY (business_id) REFERENCES businesses (id) ON DELETE CASCADE,
    CONSTRAINT fk_kitchen_ticket_branch FOREIGN KEY (branch_id) REFERENCES business_branches (id),
    CONSTRAINT fk_kitchen_ticket_sale FOREIGN KEY (sale_id) REFERENCES sales (id) ON DELETE CASCADE,
    CONSTRAINT fk_kitchen_ticket_table FOREIGN KEY (table_id) REFERENCES restaurant_tables (id),
    CONSTRAINT chk_kitchen_ticket_status CHECK (status IN ('PENDING', 'PREPARING', 'READY', 'SERVED', 'CANCELLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
