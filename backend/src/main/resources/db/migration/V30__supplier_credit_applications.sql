CREATE TABLE supplier_credit_applications (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    supplier_id CHAR(36) NOT NULL,
    source_purchase_order_id CHAR(36) NOT NULL,
    target_purchase_order_id CHAR(36) NOT NULL,
    amount DECIMAL(15,2) NOT NULL,
    applied_by CHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_supplier_credit_source (business_id,source_purchase_order_id,created_at),
    INDEX ix_supplier_credit_target (business_id,target_purchase_order_id,created_at),
    CONSTRAINT fk_supplier_credit_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_supplier_credit_supplier FOREIGN KEY (supplier_id) REFERENCES inventory_suppliers(id),
    CONSTRAINT fk_supplier_credit_source_order FOREIGN KEY (source_purchase_order_id) REFERENCES purchase_orders(id),
    CONSTRAINT fk_supplier_credit_target_order FOREIGN KEY (target_purchase_order_id) REFERENCES purchase_orders(id),
    CONSTRAINT fk_supplier_credit_user FOREIGN KEY (applied_by) REFERENCES app_users(id),
    CONSTRAINT chk_supplier_credit_application CHECK (source_purchase_order_id<>target_purchase_order_id AND amount>0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
