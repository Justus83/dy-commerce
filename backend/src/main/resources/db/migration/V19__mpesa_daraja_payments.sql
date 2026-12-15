CREATE TABLE business_mpesa_settings (
    business_id CHAR(36) NOT NULL PRIMARY KEY,
    environment VARCHAR(12) NOT NULL DEFAULT 'SANDBOX',
    shortcode VARCHAR(16) NOT NULL,
    consumer_key_ciphertext VARCHAR(500) NOT NULL,
    consumer_secret_ciphertext VARCHAR(500) NOT NULL,
    passkey_ciphertext VARCHAR(500) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_business_mpesa_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT chk_business_mpesa_environment CHECK (environment IN ('SANDBOX','PRODUCTION'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE business_payments DROP FOREIGN KEY fk_business_payment_user;
ALTER TABLE business_payments MODIFY recorded_by CHAR(36) NULL;
ALTER TABLE business_payments ADD CONSTRAINT fk_business_payment_user FOREIGN KEY (recorded_by) REFERENCES app_users(id);

CREATE TABLE payment_transactions (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    order_id CHAR(36) NOT NULL,
    provider VARCHAR(20) NOT NULL DEFAULT 'MPESA',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    amount DECIMAL(15,2) NOT NULL,
    currency CHAR(3) NOT NULL,
    phone_number VARCHAR(16) NOT NULL,
    merchant_request_id VARCHAR(100) NULL,
    checkout_request_id VARCHAR(100) NULL,
    provider_receipt VARCHAR(40) NULL,
    callback_token_hash CHAR(64) NOT NULL,
    failure_reason VARCHAR(250) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_payment_checkout (provider, checkout_request_id),
    UNIQUE KEY uq_payment_callback_token (callback_token_hash),
    INDEX ix_payment_order_status (business_id, order_id, status),
    CONSTRAINT fk_payment_transaction_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_payment_transaction_branch FOREIGN KEY (branch_id) REFERENCES business_branches(id),
    CONSTRAINT fk_payment_transaction_order FOREIGN KEY (order_id) REFERENCES customer_orders(id),
    CONSTRAINT chk_payment_transaction_status CHECK (status IN ('PENDING','SUCCEEDED','FAILED','REFUNDED')),
    CONSTRAINT chk_payment_transaction_amount CHECK (amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE payment_callback_events (
    id CHAR(36) NOT NULL PRIMARY KEY,
    payment_transaction_id CHAR(36) NOT NULL,
    result_code INT NOT NULL,
    receipt_number VARCHAR(40) NULL,
    received_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_payment_callback_transaction FOREIGN KEY (payment_transaction_id) REFERENCES payment_transactions(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
