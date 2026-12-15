CREATE TABLE business_ai_audit (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    user_id CHAR(36) NOT NULL,
    request_hash CHAR(64) NOT NULL,
    response_hash CHAR(64) NULL,
    input_tokens INT NOT NULL DEFAULT 0,
    output_tokens INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_business_ai_audit (business_id, created_at),
    CONSTRAINT fk_business_ai_audit_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_business_ai_audit_user FOREIGN KEY (user_id) REFERENCES app_users(id),
    CONSTRAINT chk_business_ai_audit_status CHECK (status IN ('SUCCEEDED','FAILED','BLOCKED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
