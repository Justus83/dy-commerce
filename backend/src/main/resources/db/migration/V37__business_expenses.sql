ALTER TABLE business_payments DROP CHECK chk_business_payment_type;
ALTER TABLE business_payments ADD CONSTRAINT chk_business_payment_type
    CHECK (payment_type IN ('SALE','PURCHASE','REFUND','ORDER','SUPPLIER_CREDIT','EXPENSE'));

CREATE TABLE business_expenses (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    category VARCHAR(80) NOT NULL,
    description VARCHAR(250) NOT NULL,
    amount DECIMAL(15,2) NOT NULL,
    payment_method VARCHAR(20) NOT NULL,
    external_reference VARCHAR(120) NULL,
    spent_on DATE NOT NULL,
    recorded_by CHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_business_expenses_date (business_id, spent_on, branch_id),
    CONSTRAINT fk_business_expense_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_business_expense_branch FOREIGN KEY (branch_id) REFERENCES business_branches(id),
    CONSTRAINT fk_business_expense_user FOREIGN KEY (recorded_by) REFERENCES app_users(id),
    CONSTRAINT chk_business_expense_amount CHECK (amount > 0),
    CONSTRAINT chk_business_expense_method CHECK (payment_method IN ('CASH','MPESA','BANK','CARD','OTHER'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
