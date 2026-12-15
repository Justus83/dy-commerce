ALTER TABLE customers
    ADD COLUMN account_user_id CHAR(36) NULL,
    ADD UNIQUE KEY uq_customers_business_account (business_id, account_user_id),
    ADD CONSTRAINT fk_customers_account_user FOREIGN KEY (account_user_id) REFERENCES app_users(id) ON DELETE SET NULL;

CREATE TABLE customer_account_preferences (
    user_id CHAR(36) NOT NULL PRIMARY KEY,
    preferred_currency CHAR(3) NULL,
    preferred_categories_json JSON NOT NULL DEFAULT (JSON_ARRAY()),
    communication_preferences_json JSON NOT NULL DEFAULT (JSON_OBJECT()),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_customer_account_preferences_user FOREIGN KEY (user_id) REFERENCES app_users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
