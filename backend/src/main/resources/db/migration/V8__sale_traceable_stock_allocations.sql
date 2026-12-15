CREATE TABLE sale_item_batch_allocations (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    sale_item_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    variant_id CHAR(36) NOT NULL,
    batch_number VARCHAR(100) NOT NULL,
    quantity DECIMAL(15,3) NOT NULL,
    INDEX ix_sale_item_batches (sale_item_id, batch_number),
    CONSTRAINT fk_sale_batch_item FOREIGN KEY (sale_item_id) REFERENCES sale_items (id) ON DELETE CASCADE,
    CONSTRAINT fk_sale_batch_variant FOREIGN KEY (business_id, variant_id) REFERENCES inventory_variants (business_id, id),
    CONSTRAINT fk_sale_batch_branch FOREIGN KEY (branch_id) REFERENCES business_branches (id),
    CONSTRAINT chk_sale_batch_quantity CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sale_item_serial_allocations (
    business_id CHAR(36) NOT NULL,
    sale_item_id CHAR(36) NOT NULL,
    serial_number VARCHAR(120) NOT NULL,
    PRIMARY KEY (sale_item_id, serial_number),
    CONSTRAINT fk_sale_serial_item FOREIGN KEY (sale_item_id) REFERENCES sale_items (id) ON DELETE CASCADE,
    CONSTRAINT fk_sale_serial_number FOREIGN KEY (business_id, serial_number) REFERENCES inventory_serials (business_id, serial_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sale_return_batch_allocations (
    return_item_id CHAR(36) NOT NULL,
    sale_batch_allocation_id CHAR(36) NOT NULL,
    quantity DECIMAL(15,3) NOT NULL,
    PRIMARY KEY (return_item_id, sale_batch_allocation_id),
    CONSTRAINT fk_return_batch_item FOREIGN KEY (return_item_id) REFERENCES sale_return_items (id) ON DELETE CASCADE,
    CONSTRAINT fk_return_batch_sale_allocation FOREIGN KEY (sale_batch_allocation_id) REFERENCES sale_item_batch_allocations (id),
    CONSTRAINT chk_return_batch_quantity CHECK (quantity > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sale_return_serial_allocations (
    return_item_id CHAR(36) NOT NULL,
    sale_item_id CHAR(36) NOT NULL,
    serial_number VARCHAR(120) NOT NULL,
    PRIMARY KEY (return_item_id, serial_number),
    CONSTRAINT fk_return_serial_item FOREIGN KEY (return_item_id) REFERENCES sale_return_items (id) ON DELETE CASCADE,
    CONSTRAINT fk_return_serial_sold_item FOREIGN KEY (sale_item_id, serial_number) REFERENCES sale_item_serial_allocations (sale_item_id, serial_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
