ALTER TABLE payment_transactions
    ADD COLUMN reconciliation_count INT NOT NULL DEFAULT 0,
    ADD COLUMN reconciliation_checked_at TIMESTAMP(6) NULL;

CREATE TABLE payment_reconciliation_events (
    id CHAR(36) NOT NULL PRIMARY KEY,
    payment_transaction_id CHAR(36) NOT NULL,
    response_code VARCHAR(20) NULL,
    result_code INT NULL,
    response_description VARCHAR(250) NOT NULL,
    checked_by CHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_payment_reconciliation_transaction (payment_transaction_id,created_at),
    CONSTRAINT fk_payment_reconciliation_transaction FOREIGN KEY (payment_transaction_id) REFERENCES payment_transactions(id) ON DELETE CASCADE,
    CONSTRAINT fk_payment_reconciliation_user FOREIGN KEY (checked_by) REFERENCES app_users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
