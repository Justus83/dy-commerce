CREATE TABLE business_ai_communication_preferences (
    business_id CHAR(36) NOT NULL PRIMARY KEY,
    communication_style VARCHAR(500) NOT NULL DEFAULT 'Helpful, concise, and warm',
    boundaries VARCHAR(1000) NOT NULL DEFAULT 'Do not invent prices, stock, promises, policies, or order status. Ask staff for help when unsure.',
    updated_by CHAR(36) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_business_ai_communication_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_business_ai_communication_user FOREIGN KEY (updated_by) REFERENCES app_users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
