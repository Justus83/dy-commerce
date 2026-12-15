ALTER TABLE business_mpesa_settings
    ADD COLUMN initiator_name VARCHAR(100) NULL,
    ADD COLUMN reversal_security_credential_ciphertext VARCHAR(1000) NULL;

CREATE TABLE mpesa_reversals (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    payment_transaction_id CHAR(36) NOT NULL,
    amount DECIMAL(15,2) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    callback_token_hash CHAR(64) NOT NULL,
    originator_conversation_id VARCHAR(100) NULL,
    conversation_id VARCHAR(100) NULL,
    result_code INT NULL,
    result_description VARCHAR(250) NULL,
    callback_received_at TIMESTAMP(6) NULL,
    requested_by CHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_mpesa_reversal_payment (payment_transaction_id),
    UNIQUE KEY uq_mpesa_reversal_callback (callback_token_hash),
    INDEX ix_mpesa_reversal_business_status (business_id, status, created_at),
    CONSTRAINT fk_mpesa_reversal_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_mpesa_reversal_branch FOREIGN KEY (branch_id) REFERENCES business_branches(id),
    CONSTRAINT fk_mpesa_reversal_payment FOREIGN KEY (payment_transaction_id) REFERENCES payment_transactions(id),
    CONSTRAINT fk_mpesa_reversal_user FOREIGN KEY (requested_by) REFERENCES app_users(id),
    CONSTRAINT chk_mpesa_reversal_status CHECK (status IN ('PENDING','SUBMISSION_UNKNOWN','SUCCEEDED','FAILED')),
    CONSTRAINT chk_mpesa_reversal_amount CHECK (amount > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
