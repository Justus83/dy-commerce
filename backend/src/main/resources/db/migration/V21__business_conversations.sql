CREATE TABLE business_conversations (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    channel VARCHAR(20) NOT NULL DEFAULT 'INTERNAL',
    external_contact_id VARCHAR(190) NULL,
    contact_name VARCHAR(160) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    assigned_to CHAR(36) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    INDEX ix_conversation_business_status (business_id,status,updated_at),
    CONSTRAINT fk_conversation_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_conversation_assigned FOREIGN KEY (assigned_to) REFERENCES app_users(id),
    CONSTRAINT chk_conversation_channel CHECK (channel IN ('INTERNAL','WHATSAPP','INSTAGRAM')),
    CONSTRAINT chk_conversation_status CHECK (status IN ('ACTIVE','PAUSED','HUMAN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE business_conversation_messages (
    id CHAR(36) NOT NULL PRIMARY KEY,
    conversation_id CHAR(36) NOT NULL,
    direction VARCHAR(12) NOT NULL,
    sender_type VARCHAR(12) NOT NULL,
    sender_id CHAR(36) NULL,
    body TEXT NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX ix_conversation_messages (conversation_id,created_at),
    CONSTRAINT fk_conversation_message FOREIGN KEY (conversation_id) REFERENCES business_conversations(id) ON DELETE CASCADE,
    CONSTRAINT fk_conversation_message_sender FOREIGN KEY (sender_id) REFERENCES app_users(id),
    CONSTRAINT chk_conversation_direction CHECK (direction IN ('INBOUND','OUTBOUND')),
    CONSTRAINT chk_conversation_sender_type CHECK (sender_type IN ('CUSTOMER','STAFF','AI_DRAFT'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
