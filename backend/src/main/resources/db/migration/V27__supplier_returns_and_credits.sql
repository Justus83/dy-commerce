ALTER TABLE purchase_order_items
    ADD COLUMN returned_quantity DECIMAL(15,3) NOT NULL DEFAULT 0.000;

ALTER TABLE inventory_serials
    ADD COLUMN supplier_id CHAR(36) NULL,
    ADD CONSTRAINT fk_inventory_serial_supplier FOREIGN KEY (supplier_id) REFERENCES inventory_suppliers(id) ON DELETE SET NULL;

ALTER TABLE stock_movements DROP CHECK chk_stock_movements_type;
ALTER TABLE stock_movements ADD CONSTRAINT chk_stock_movements_type
    CHECK (movement_type IN ('RECEIVE','ADJUSTMENT','SALE','RETURN','ONLINE_ORDER','ONLINE_CANCEL','TABLE_RESERVE','TABLE_RELEASE','TABLE_SETTLED','WARRANTY_REPLACEMENT','SUPPLIER_RETURN'));

ALTER TABLE business_payments DROP CHECK chk_business_payment_type;
ALTER TABLE business_payments ADD CONSTRAINT chk_business_payment_type
    CHECK (payment_type IN ('SALE','PURCHASE','REFUND','ORDER','SUPPLIER_CREDIT'));

CREATE TABLE purchase_receipt_batches (
    id CHAR(36) NOT NULL PRIMARY KEY,
    purchase_order_item_id CHAR(36) NOT NULL,
    batch_number VARCHAR(100) NOT NULL,
    received_quantity DECIMAL(15,3) NOT NULL,
    returned_quantity DECIMAL(15,3) NOT NULL DEFAULT 0.000,
    UNIQUE KEY uq_purchase_receipt_batch (purchase_order_item_id,batch_number),
    CONSTRAINT fk_purchase_receipt_batch_line FOREIGN KEY (purchase_order_item_id) REFERENCES purchase_order_items(id),
    CONSTRAINT chk_purchase_receipt_batch_qty CHECK (received_quantity > 0 AND returned_quantity >= 0 AND returned_quantity <= received_quantity)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE purchase_receipt_serials (
    id CHAR(36) NOT NULL PRIMARY KEY,
    purchase_order_item_id CHAR(36) NOT NULL,
    inventory_serial_id CHAR(36) NOT NULL,
    UNIQUE KEY uq_purchase_receipt_serial (inventory_serial_id),
    CONSTRAINT fk_purchase_receipt_serial_line FOREIGN KEY (purchase_order_item_id) REFERENCES purchase_order_items(id),
    CONSTRAINT fk_purchase_receipt_serial_inventory FOREIGN KEY (inventory_serial_id) REFERENCES inventory_serials(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE supplier_returns (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    purchase_order_id CHAR(36) NOT NULL,
    supplier_id CHAR(36) NOT NULL,
    return_number VARCHAR(40) NOT NULL,
    credit_amount DECIMAL(15,2) NOT NULL,
    reason VARCHAR(300) NOT NULL,
    supplier_credit_reference VARCHAR(120) NULL,
    processed_by CHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_supplier_return_number (business_id,return_number),
    INDEX ix_supplier_returns_order (business_id,purchase_order_id,created_at),
    CONSTRAINT fk_supplier_return_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_supplier_return_branch FOREIGN KEY (branch_id) REFERENCES business_branches(id),
    CONSTRAINT fk_supplier_return_purchase FOREIGN KEY (purchase_order_id) REFERENCES purchase_orders(id),
    CONSTRAINT fk_supplier_return_supplier FOREIGN KEY (supplier_id) REFERENCES inventory_suppliers(id),
    CONSTRAINT fk_supplier_return_user FOREIGN KEY (processed_by) REFERENCES app_users(id),
    CONSTRAINT chk_supplier_return_amount CHECK (credit_amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE supplier_return_items (
    id CHAR(36) NOT NULL PRIMARY KEY,
    return_id CHAR(36) NOT NULL,
    purchase_order_item_id CHAR(36) NOT NULL,
    variant_id CHAR(36) NOT NULL,
    quantity DECIMAL(15,3) NOT NULL,
    unit_cost DECIMAL(15,2) NOT NULL,
    credit_amount DECIMAL(15,2) NOT NULL,
    batch_number VARCHAR(100) NULL,
    CONSTRAINT fk_supplier_return_item_return FOREIGN KEY (return_id) REFERENCES supplier_returns(id) ON DELETE CASCADE,
    CONSTRAINT fk_supplier_return_item_purchase_line FOREIGN KEY (purchase_order_item_id) REFERENCES purchase_order_items(id),
    CONSTRAINT fk_supplier_return_item_variant FOREIGN KEY (variant_id) REFERENCES inventory_variants(id),
    CONSTRAINT chk_supplier_return_item CHECK (quantity > 0 AND unit_cost >= 0 AND credit_amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE supplier_return_serials (
    id CHAR(36) NOT NULL PRIMARY KEY,
    return_item_id CHAR(36) NOT NULL,
    inventory_serial_id CHAR(36) NOT NULL,
    UNIQUE KEY uq_returned_supplier_serial (inventory_serial_id),
    CONSTRAINT fk_supplier_return_serial_item FOREIGN KEY (return_item_id) REFERENCES supplier_return_items(id) ON DELETE CASCADE,
    CONSTRAINT fk_supplier_return_serial_inventory FOREIGN KEY (inventory_serial_id) REFERENCES inventory_serials(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
