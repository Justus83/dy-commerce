CREATE TABLE personal_assistant_messages (
    id CHAR(36) NOT NULL PRIMARY KEY,
    user_id CHAR(36) NOT NULL,
    billing_business_id CHAR(36) NOT NULL,
    role VARCHAR(12) NOT NULL,
    body TEXT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_personal_assistant_history (user_id,billing_business_id,created_at),
    CONSTRAINT chk_personal_assistant_role CHECK (role IN ('USER','ASSISTANT')),
    CONSTRAINT fk_personal_assistant_user FOREIGN KEY (user_id) REFERENCES app_users(id) ON DELETE CASCADE,
    CONSTRAINT fk_personal_assistant_business FOREIGN KEY (billing_business_id) REFERENCES businesses(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
