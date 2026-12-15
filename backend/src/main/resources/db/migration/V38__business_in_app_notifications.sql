CREATE TABLE business_notification_settings (
    business_id CHAR(36) NOT NULL PRIMARY KEY,
    payment_alerts BOOLEAN NOT NULL DEFAULT TRUE,
    expense_alerts BOOLEAN NOT NULL DEFAULT TRUE,
    staff_activity_alerts BOOLEAN NOT NULL DEFAULT TRUE,
    updated_by CHAR(36) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_business_notification_settings_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_business_notification_settings_user FOREIGN KEY (updated_by) REFERENCES app_users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE business_in_app_notifications (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    recipient_user_id CHAR(36) NOT NULL,
    category VARCHAR(20) NOT NULL,
    event_type VARCHAR(40) NOT NULL,
    title VARCHAR(160) NOT NULL,
    body VARCHAR(500) NOT NULL,
    reference_id CHAR(36) NOT NULL,
    read_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_business_notification_event (recipient_user_id,event_type,reference_id),
    INDEX ix_business_notification_inbox (recipient_user_id,read_at,created_at),
    CONSTRAINT fk_business_notification_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_business_notification_branch FOREIGN KEY (branch_id) REFERENCES business_branches(id),
    CONSTRAINT fk_business_notification_recipient FOREIGN KEY (recipient_user_id) REFERENCES app_users(id),
    CONSTRAINT chk_business_notification_category CHECK (category IN ('PAYMENT','EXPENSE','STAFF'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
