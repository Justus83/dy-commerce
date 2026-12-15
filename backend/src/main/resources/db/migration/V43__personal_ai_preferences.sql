CREATE TABLE user_ai_preferences (
    user_id CHAR(36) NOT NULL PRIMARY KEY,
    communication_style VARCHAR(500) NOT NULL DEFAULT 'Clear, natural, and respectful',
    boundaries VARCHAR(1000) NOT NULL DEFAULT 'Do not make commitments, invent facts, or send messages. Return a draft for me to review.',
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_user_ai_preferences_user FOREIGN KEY (user_id) REFERENCES app_users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
