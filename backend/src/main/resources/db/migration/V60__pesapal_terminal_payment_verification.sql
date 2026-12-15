CREATE TABLE pesapal_pos_settlements (
    id CHAR(36) NOT NULL PRIMARY KEY,
    provider_transaction_id BIGINT NOT NULL,
    confirmation_code VARCHAR(80) NOT NULL,
    merchant_reference VARCHAR(120) NOT NULL,
    business_id CHAR(36) NOT NULL,
    branch_id CHAR(36) NOT NULL,
    sale_id CHAR(36) NOT NULL,
    amount DECIMAL(15,2) NOT NULL,
    currency CHAR(3) NOT NULL,
    payment_option VARCHAR(40) NOT NULL,
    verified_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_pesapal_transaction (provider_transaction_id),
    UNIQUE KEY uq_pesapal_confirmation (confirmation_code),
    UNIQUE KEY uq_pesapal_sale (sale_id),
    CONSTRAINT fk_pesapal_settlement_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_pesapal_settlement_branch FOREIGN KEY (branch_id) REFERENCES business_branches(id),
    CONSTRAINT fk_pesapal_settlement_sale FOREIGN KEY (sale_id) REFERENCES sales(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
