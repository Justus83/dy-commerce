CREATE TABLE website_chat_sessions (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    conversation_id CHAR(36) NOT NULL,
    token_hash CHAR(64) NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    last_message_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_website_chat_token_hash (token_hash),
    UNIQUE KEY uq_website_chat_conversation (conversation_id),
    INDEX ix_website_chat_business (business_id,expires_at),
    CONSTRAINT fk_website_chat_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_website_chat_conversation FOREIGN KEY (conversation_id) REFERENCES business_conversations(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
