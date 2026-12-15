CREATE TABLE business_messaging_channels (
    business_id CHAR(36) NOT NULL,
    channel VARCHAR(20) NOT NULL,
    external_account_id VARCHAR(190) NOT NULL,
    access_token_ciphertext TEXT NOT NULL,
    app_secret_ciphertext TEXT NOT NULL,
    webhook_verify_hash CHAR(64) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    connected_by CHAR(36) NOT NULL,
    connected_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (business_id, channel),
    UNIQUE KEY uq_messaging_channel_external (channel, external_account_id),
    CONSTRAINT chk_messaging_channel_type CHECK (channel IN ('WHATSAPP','INSTAGRAM')),
    CONSTRAINT fk_messaging_channel_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_messaging_channel_user FOREIGN KEY (connected_by) REFERENCES app_users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE business_conversations
    ADD COLUMN last_inbound_at TIMESTAMP(6) NULL,
    ADD COLUMN consent_at TIMESTAMP(6) NULL;

CREATE TABLE business_messaging_webhook_events (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    channel VARCHAR(20) NOT NULL,
    provider_message_id VARCHAR(190) NOT NULL,
    processed_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_messaging_event_provider_id (channel, provider_message_id),
    CONSTRAINT fk_messaging_event_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
