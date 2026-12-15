ALTER TABLE business_expenses
    ADD COLUMN status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    ADD COLUMN voided_by CHAR(36) NULL,
    ADD COLUMN voided_at TIMESTAMP(6) NULL,
    ADD COLUMN void_reason VARCHAR(250) NULL,
    ADD CONSTRAINT chk_business_expense_status CHECK (status IN ('ACTIVE','VOIDED')),
    ADD CONSTRAINT fk_business_expense_voided_by FOREIGN KEY (voided_by) REFERENCES app_users(id);

ALTER TABLE business_payments DROP CHECK chk_business_payment_type;
ALTER TABLE business_payments ADD CONSTRAINT chk_business_payment_type
    CHECK (payment_type IN ('SALE','PURCHASE','REFUND','ORDER','SUPPLIER_CREDIT','EXPENSE','EXPENSE_VOID'));

CREATE TABLE business_expense_events (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    expense_id CHAR(36) NOT NULL,
    actor_user_id CHAR(36) NOT NULL,
    event_type VARCHAR(16) NOT NULL,
    reason VARCHAR(250) NULL,
    old_values JSON NULL,
    new_values JSON NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_expense_events (business_id,expense_id,created_at),
    CONSTRAINT fk_expense_event_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_expense_event_expense FOREIGN KEY (expense_id) REFERENCES business_expenses(id),
    CONSTRAINT fk_expense_event_actor FOREIGN KEY (actor_user_id) REFERENCES app_users(id),
    CONSTRAINT chk_expense_event_type CHECK (event_type IN ('CORRECTED','VOIDED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
