CREATE TABLE business_media_images (
    id CHAR(36) NOT NULL PRIMARY KEY,
    business_id CHAR(36) NOT NULL,
    storage_name VARCHAR(80) NOT NULL,
    content_type VARCHAR(32) NOT NULL,
    byte_size BIGINT NOT NULL,
    uploaded_by CHAR(36) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    UNIQUE KEY uq_business_media_storage (business_id, storage_name),
    INDEX ix_business_media_recent (business_id, created_at),
    CONSTRAINT fk_business_media_business FOREIGN KEY (business_id) REFERENCES businesses(id) ON DELETE CASCADE,
    CONSTRAINT fk_business_media_user FOREIGN KEY (uploaded_by) REFERENCES app_users(id),
    CONSTRAINT chk_business_media_type CHECK (content_type IN ('image/jpeg','image/png')),
    CONSTRAINT chk_business_media_size CHECK (byte_size > 0 AND byte_size <= 6291456)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
