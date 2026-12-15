ALTER TABLE business_ai_communication_preferences
    ADD COLUMN auto_reply_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN auto_reply_limit_per_hour INT NOT NULL DEFAULT 20,
    ADD CONSTRAINT chk_business_ai_auto_reply_limit CHECK (auto_reply_limit_per_hour BETWEEN 1 AND 100);
