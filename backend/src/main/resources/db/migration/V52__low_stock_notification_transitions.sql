CREATE TABLE business_low_stock_alert_state (
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    variant_id CHAR(36) NOT NULL,
    alert_active BOOLEAN NOT NULL DEFAULT FALSE,
    alert_reference_id CHAR(36) NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (business_id,branch_id,variant_id),
    CONSTRAINT fk_low_stock_alert_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_low_stock_alert_branch FOREIGN KEY (branch_id) REFERENCES business_branches(id) ON DELETE CASCADE,
    CONSTRAINT fk_low_stock_alert_variant FOREIGN KEY (variant_id) REFERENCES inventory_variants(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE business_in_app_notifications
    DROP CHECK chk_business_notification_category,
    ADD CONSTRAINT chk_business_notification_category
        CHECK (category IN ('PAYMENT','EXPENSE','STAFF','LOW_STOCK'));
